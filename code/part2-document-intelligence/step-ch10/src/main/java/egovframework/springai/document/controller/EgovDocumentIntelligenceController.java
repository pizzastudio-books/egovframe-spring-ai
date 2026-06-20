package egovframework.springai.document.controller;

import egovframework.springai.document.domain.DocumentAnalysis;
import egovframework.springai.document.domain.OfficialDocument;
import egovframework.springai.document.domain.ReplyDraft;
import egovframework.springai.document.domain.ReplyType;
import egovframework.springai.document.service.DocumentAnalysisException;
import egovframework.springai.document.service.EgovDocumentAnalysisService;
import egovframework.springai.document.service.EgovReplyDraftService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 8장 — 수신 공문 분석 및 답신 초안 생성 API.
 *
 * <p>본 컨트롤러는 두 가지 엔드포인트를 제공한다.
 *
 * <ul>
 *   <li>{@code POST /api/v2/documents/analyze} — 분석만 수행</li>
 *   <li>{@code POST /api/v2/documents/draft-reply} — 분석 + 답신 초안까지</li>
 * </ul>
 *
 * <p>두 엔드포인트를 분리한 이유는 운영상 흔한 흐름 때문이다:
 * <ol>
 *   <li>접수 즉시 모든 공문을 분석한다 — 대시보드에 띄움.</li>
 *   <li>회신이 필요한 공문에 대해서만 담당자가 별도 호출로 초안 생성.</li>
 * </ol>
 *
 * <p>본 API는 인증·권한이 빠져 있다. 실제 운영 환경에서는 eGovFrame 권한관리
 * 컴포넌트(또는 Spring Security)로 부서별 접근 권한을 강제해야 한다. 본 챕터의
 * 범위는 LLM 활용 패턴이므로 인증은 의도적으로 다음 장으로 미룬다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@RestController
@RequestMapping("/api/v2/documents")
@RequiredArgsConstructor
public class EgovDocumentIntelligenceController {

    private final EgovDocumentAnalysisService analysisService;
    private final EgovReplyDraftService replyDraftService;

    /**
     * 수신 공문을 분석하여 분류·요약·결정사항·회신유형·담당부서 후보를 반환한다.
     *
     * <p>본 엔드포인트는 LLM 호출 1회로 단순하다. 동기 호출이므로 평균 응답
     * 시간은 외부 LLM 기준 3~10초, 망분리 Ollama 기준 5~15초 수준이다.
     * 9장에서 SSE 스트리밍과 야간 배치 처리를 도입한다.
     */
    @PostMapping("/analyze")
    public ResponseEntity<?> analyze(@Valid @RequestBody OfficialDocument document) {
        try {
            DocumentAnalysis analysis = analysisService.analyze(document);
            return ResponseEntity.ok(Map.of(
                    "status", "OK",
                    "documentId", document.documentId(),
                    "analysis", analysis
            ));
        } catch (DocumentAnalysisException e) {
            log.warn("분석 실패 — documentId={}, message={}", document.documentId(), e.getMessage());
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of(
                    "status", "ANALYSIS_FAILED",
                    "documentId", document.documentId(),
                    "message", e.getMessage()
            ));
        }
    }

    /**
     * 수신 공문을 분석한 뒤, 회신이 필요하면 답신 초안까지 생성한다.
     *
     * <p>회신 불필요(참고통보 등)이면 초안은 생성하지 않고 분석 결과만 반환한다.
     * 이렇게 두면 토큰 비용이 절반 이하로 떨어진다 — 운영상 의미가 매우 크다.
     */
    @PostMapping("/draft-reply")
    public ResponseEntity<?> draftReply(@Valid @RequestBody OfficialDocument document) {
        try {
            DocumentAnalysis analysis = analysisService.analyze(document);

            boolean replyNeeded = analysis.replyType() == ReplyType.REPLY_REQUIRED
                    || analysis.replyType() == ReplyType.ACKNOWLEDGE;

            if (!replyNeeded) {
                log.info("회신 불필요로 분석됨 — 초안 생략. documentId={}, replyType={}",
                         document.documentId(), analysis.replyType());
                return ResponseEntity.ok(Map.of(
                        "status", "NO_REPLY_NEEDED",
                        "documentId", document.documentId(),
                        "analysis", analysis
                ));
            }

            ReplyDraft draft = replyDraftService.draft(document, analysis);
            return ResponseEntity.ok(Map.of(
                    "status", "DRAFTED",
                    "documentId", document.documentId(),
                    "analysis", analysis,
                    "draft", draft
            ));

        } catch (DocumentAnalysisException e) {
            log.warn("초안 생성 전 분석 실패 — documentId={}, message={}",
                     document.documentId(), e.getMessage());
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(Map.of(
                    "status", "ANALYSIS_FAILED",
                    "documentId", document.documentId(),
                    "message", e.getMessage()
            ));
        }
    }
}
