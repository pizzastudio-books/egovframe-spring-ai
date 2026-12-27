package egovframework.springai.document.service;

import egovframework.springai.document.domain.DocumentAnalysis;
import egovframework.springai.document.domain.DocumentCategory;
import egovframework.springai.document.domain.OfficialDocument;
import egovframework.springai.document.domain.ReplyType;
import egovframework.springai.document.prompt.DocumentPromptTemplates;
import egovframework.springai.minwon.config.EgovMinwonProperties;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@link EgovDocumentAnalysisService}의 8장 기이 구현체.
 *
 * <p>4장 {@code EgovMinwonClassifyServiceImpl}을 모범으로 삼고, 차이점만 표시한다:
 * <ul>
 *   <li>응답 도메인이 더 복잡하다. 리스트 2개와 중첩 record 검증.</li>
 *   <li>{@link DocumentAnalysis#isInternallyConsistent()}로 필드 간 의존성을 추가 검증.</li>
 *   <li>입력 도메인이 사용자 메시지로 들어가는 방식이 {@code OfficialDocument#toPromptInput()}으로 위임.</li>
 * </ul>
 *
 * <p>이 장에서는 2부 4장과 같이 단순 직접 재시도 패턴을 사용한다(Spring Retry
 * 의존성 회피). 9장에서 배치, 스트리밍을 다룰 때 재시도 정책을 본격적으로 손본다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Service
public class EgovDocumentAnalysisServiceImpl implements EgovDocumentAnalysisService {

    /** 처음 호출 + 재시도 2회 = 최대 3회. 분석은 비용, 지연이 더 크므로 분류와 같은 값으로 유지. */
    private static final int MAX_RETRIES = 2;

    private final ChatClient analysisChatClient;
    private final DocumentPromptTemplates promptTemplates;
    private final EgovMinwonProperties properties;
    private final Validator validator;
    private final BeanOutputConverter<DocumentAnalysis> converter;

    public EgovDocumentAnalysisServiceImpl(@Qualifier("documentAnalysisChatClient") ChatClient analysisChatClient,
                                           DocumentPromptTemplates promptTemplates,
                                           EgovMinwonProperties properties,
                                           Validator validator) {
        this.analysisChatClient = analysisChatClient;
        this.promptTemplates = promptTemplates;
        this.properties = properties;
        this.validator = validator;
        this.converter = new BeanOutputConverter<>(DocumentAnalysis.class);
    }

    @Override
    public DocumentAnalysis analyze(OfficialDocument document) {
        if (document == null) {
            throw new IllegalArgumentException("공문 객체가 null입니다.");
        }

        Set<ConstraintViolation<OfficialDocument>> inputViolations = validator.validate(document);
        if (!inputViolations.isEmpty()) {
            String details = inputViolations.stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .collect(Collectors.joining("; "));
            throw new IllegalArgumentException("입력 공문 검증 실패 — " + details);
        }

        String systemMessage = buildSystemMessage();
        String userMessage = document.toPromptInput();

        DocumentAnalysisException lastFailure = null;

        for (int attempt = 1; attempt <= MAX_RETRIES + 1; attempt++) {
            String rawResponse = null;
            try {
                log.debug("공문 분석 호출 {} / {} — documentId={}",
                          attempt, MAX_RETRIES + 1, document.documentId());

                rawResponse = analysisChatClient.prompt()
                        .system(systemMessage)
                        .user(userMessage)
                        .call()
                        .content();

                DocumentAnalysis result = converter.convert(rawResponse);

                if (result == null) {
                    throw new DocumentAnalysisException("BeanOutputConverter가 null을 반환했습니다.");
                }

                // 1) Bean Validation
                Set<ConstraintViolation<DocumentAnalysis>> violations = validator.validate(result);
                if (!violations.isEmpty()) {
                    String details = violations.stream()
                            .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                            .collect(Collectors.joining("; "));
                    throw new DocumentAnalysisException("응답 검증 실패 — " + details);
                }

                // 2) 필드 간 의존성 검증 (Bean Validation으로 표현 곤란)
                if (!result.isInternallyConsistent()) {
                    throw new DocumentAnalysisException(
                            "응답 일관성 위반 — replyType=" + result.replyType()
                                    + ", deptCandidates=" + result.departmentCandidates().size());
                }

                log.info("공문 분석 성공 — documentId={}, category={}, replyType={}, attempt={}",
                         document.documentId(), result.category(), result.replyType(), attempt);
                return result;

            } catch (Exception e) {
                log.warn("공문 분석 시도 {}/{} 실패 — documentId={}, raw='{}', error={}",
                         attempt,
                         MAX_RETRIES + 1,
                         document.documentId(),
                         truncate(rawResponse, 300),
                         e.getMessage());
                lastFailure = (e instanceof DocumentAnalysisException de)
                        ? de
                        : new DocumentAnalysisException("공문 분석 응답 변환 실패", e);
            }
        }

        throw lastFailure != null
                ? lastFailure
                : new DocumentAnalysisException("알 수 없는 사유로 분석에 실패했습니다.");
    }

    private String buildSystemMessage() {
        String categories = Arrays.stream(DocumentCategory.values())
                .map(DocumentCategory::label)
                .collect(Collectors.joining(", "));
        String replyTypes = Arrays.stream(ReplyType.values())
                .map(ReplyType::label)
                .collect(Collectors.joining(", "));

        return promptTemplates.renderAnalyzeSystem(
                properties.getOrgName(),
                LocalDate.now().toString(),
                categories,
                replyTypes,
                converter.getFormat()
        );
    }

    private static String truncate(String s, int max) {
        if (s == null) return "(null)";
        return s.length() <= max ? s : s.substring(0, max) + "...(truncated)";
    }
}
