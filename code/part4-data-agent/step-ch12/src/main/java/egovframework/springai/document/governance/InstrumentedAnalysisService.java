package egovframework.springai.document.governance;

import egovframework.springai.document.domain.DocumentAnalysis;
import egovframework.springai.document.domain.OfficialDocument;
import egovframework.springai.document.service.DocumentAnalysisException;
import egovframework.springai.document.service.EgovDocumentAnalysisService;
import egovframework.springai.minwon.advisor.PiiMaskAdvisor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * 분석 호출에 감사 로그, 시맨틱 캐시, 비용 추적을 둘러 입히는 데코레이터.
 *
 * <p>이 클래스는 {@link EgovDocumentAnalysisService}를 구현하면서 8장의 기본 구현체를
 * 내부에서 호출한다. 클래식 데코레이터 패턴.
 *
 * <p>{@link Primary} 어노테이션으로 본 빈을 1차 주입 대상으로 지정한다. 컨트롤러나
 * 배치 서비스는 {@code EgovDocumentAnalysisService}로 의존성을 받으면 자동으로 본
 * 데코레이터를 통과한다.
 *
 * <p>호출 흐름:
 * <ol>
 *   <li>시맨틱 캐시 조회: 적중하면 LLM 호출 없이 캐시된 결과 반환.</li>
 *   <li>비적중이면 위임체 호출.</li>
 *   <li>성공 시 캐시 저장 + 감사 로그 기록 + 비용 누적.</li>
 *   <li>실패 시 감사 로그(실패 표시) + 예외 그대로 throw.</li>
 * </ol>
 *
 * <p>토큰 수는 이 장에선 단순 길이 기반 추정값을 쓴다. 실제 운영에서는 Spring AI
 * 1.0.x의 {@code ChatResponse#getMetadata().getUsage()}로 정확한 값을 얻지만, 이 장의
 * 8장 구현체는 {@code .call().content()}만 호출하므로 메타데이터를 받지 않는다.
 * 정확한 비용 추적이 필요해지는 시점은 본격 운영 단계이며, 그때 구현체에 메타데이터
 * 노출을 추가하면 본 데코레이터가 그대로 더 정확한 값을 받게 된다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Service
@Primary
public class InstrumentedAnalysisService implements EgovDocumentAnalysisService {

    /** 캐시 네임스페이스: 도메인 단위로 분리. */
    private static final String CACHE_NAMESPACE = "document-analysis";

    /** 단순 토큰 추정: 한국어 평균 1자 ≒ 1.5 토큰 (러프). */
    private static final double TOKEN_PER_CHAR = 1.5;

    private final EgovDocumentAnalysisService delegate;
    private final SemanticCache semanticCache;
    private final AuditLogStore auditLogStore;
    private final CostTracker costTracker;
    private final com.fasterxml.jackson.databind.ObjectMapper mapper =
            new com.fasterxml.jackson.databind.ObjectMapper();

    /**
     * {@code @Qualifier}로 명시한 빈 이름을 통해 8장의 기본 구현체를 직접 주입한다.
     * 이 클래스 자체가 {@code @Primary}로 등록되므로 빈 이름 없이 의존을 받으면
     * 무한 재귀가 발생한다.
     */
    public InstrumentedAnalysisService(
            @Qualifier("egovDocumentAnalysisServiceImpl") EgovDocumentAnalysisService delegate,
            SemanticCache semanticCache,
            AuditLogStore auditLogStore,
            CostTracker costTracker) {
        this.delegate = delegate;
        this.semanticCache = semanticCache;
        this.auditLogStore = auditLogStore;
        this.costTracker = costTracker;
    }

    @Override
    public DocumentAnalysis analyze(OfficialDocument document) {
        long t0 = System.currentTimeMillis();

        String cacheKey = PiiMaskAdvisor.maskPii(document.toPromptInput());
        Optional<String> cached = semanticCache.lookup(CACHE_NAMESPACE, cacheKey);
        if (cached.isPresent()) {
            try {
                DocumentAnalysis cachedResult = mapper.readValue(cached.get(), DocumentAnalysis.class);
                log.info("분석 캐시 적중 — documentId={}", document.documentId());
                recordAudit(document, cachedResult, t0, true, null);
                return cachedResult;
            } catch (Exception e) {
                log.warn("캐시 역직렬화 실패, 정상 흐름 진행 — documentId={}", document.documentId());
            }
        }

        try {
            DocumentAnalysis result = delegate.analyze(document);

            try {
                semanticCache.store(CACHE_NAMESPACE, cacheKey, mapper.writeValueAsString(result));
            } catch (Exception e) {
                log.warn("캐시 적재 실패 — documentId={}", document.documentId());
            }

            recordAudit(document, result, t0, false, null);
            return result;

        } catch (DocumentAnalysisException e) {
            recordAudit(document, null, t0, false, e.getMessage());
            throw e;
        }
    }

    private void recordAudit(OfficialDocument document,
                             DocumentAnalysis result,
                             long t0,
                             boolean cacheHit,
                             String error) {
        long latency = System.currentTimeMillis() - t0;

        // 캐시 적중 시에는 모델 호출이 없으므로 비용 0.
        String model = cacheHit ? "(cache-hit)" : detectModelFromActuator();
        long promptTokens = cacheHit ? 0L : (long) (document.toPromptInput().length() * TOKEN_PER_CHAR);
        long completionTokens;
        try {
            completionTokens = cacheHit ? 0L
                    : (result == null ? 0L : (long) (mapper.writeValueAsString(result).length() * TOKEN_PER_CHAR));
        } catch (Exception e) {
            completionTokens = 0L;
        }

        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (correlationId == null) correlationId = UUID.randomUUID().toString();

        Map<String, String> meta = new HashMap<>();
        meta.put("cacheHit", String.valueOf(cacheHit));
        if (error != null) meta.put("error", truncate(PiiMaskAdvisor.maskPii(error), 200));

        AuditLogEntry entry = new AuditLogEntry(
                correlationId,
                LocalDateTime.now(),
                resolveUserId(),
                resolveIp(),
                "/api/v2/documents/analyze",
                truncate(PiiMaskAdvisor.maskPii(document.toPromptInput()), 500),
                result == null ? "(error)" : truncate(PiiMaskAdvisor.maskPii(result.summary()), 500),
                model,
                0.0,
                promptTokens,
                completionTokens,
                latency,
                List.of(),
                meta
        );
        auditLogStore.save(entry);
        if (!cacheHit) {
            costTracker.record(model, promptTokens, completionTokens);
        }
    }

    /**
     * 이 장에서는 spring.ai 활성 모델을 단순 감지한다. 운영 환경에서는
     * ChatOptions에서 받은 model 이름을 정확히 기록하는 편이 정확하다.
     */
    private String detectModelFromActuator() {
        // 학습용 단순값. 실제 운영시 ChatResponse Usage 메타로 교체.
        return "gpt-4o-mini";
    }

    private String resolveUserId() {
        // eGovFrame 세션과의 통합은 장 범위 밖이라 단순 익명 처리.
        return MDC.get("userId") != null ? MDC.get("userId") : "anonymous";
    }

    private String resolveIp() {
        try {
            RequestAttributes attrs = RequestContextHolder.currentRequestAttributes();
            if (attrs instanceof ServletRequestAttributes sra) {
                return sra.getRequest().getRemoteAddr();
            }
        } catch (IllegalStateException ignored) {
            // 배치 컨텍스트에선 HTTP 요청이 없음.
        }
        return "n/a";
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
