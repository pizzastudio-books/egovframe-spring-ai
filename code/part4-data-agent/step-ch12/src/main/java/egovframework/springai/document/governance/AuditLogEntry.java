package egovframework.springai.document.governance;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 감사 로그 표준 1건.
 *
 * <p>본 record는 이 책 거버넌스 장의 핵심 산출물이다. LLM 호출이 일어날 때마다
 * 본 record가 한 건 생성되어 영구 저장된다. 정보공개 청구가 들어왔을 때 "어떤
 * 답변이 어떤 모델, 어떤 컨텍스트, 어떤 비용으로 나왔는지" 추적할 때 기준이 되는 기록.
 *
 * <p>필드 구성은 다음 5가지 운영 질문에 답하도록 설계되었다.
 * <ol>
 *   <li>누가 호출했는가: {@code userId}, {@code requestIp}</li>
 *   <li>무엇을 입력했는가: {@code maskedPrompt}</li>
 *   <li>어떤 모델이 답했는가: {@code model}, {@code temperature}</li>
 *   <li>토큰을 몇 개 사용했는가: {@code promptTokens}, {@code completionTokens}</li>
 *   <li>출처는 무엇인가: {@code sourceIds}</li>
 * </ol>
 *
 * <p>{@code maskedPrompt}는 2부 5장의 PiiMaskAdvisor를 통과한 결과다.
 * 원본 프롬프트는 절대 저장하지 않는다. 개인정보 침해 사고를 원천 방어.
 *
 * @param correlationId  HTTP 요청 ↔ LLM 호출을 묶는 추적 ID
 * @param timestamp      호출 시각
 * @param userId         호출자(eGovFrame 세션). 알 수 없으면 "anonymous"
 * @param requestIp      호출자 IP
 * @param endpoint       호출된 컨트롤러 경로 (예: "/api/v2/documents/analyze")
 * @param maskedPrompt   PII 마스킹된 시스템+사용자 메시지(앞부분만)
 * @param maskedResponse 응답 본문(앞부분만)
 * @param model          모델 식별자 (예: "gpt-4o-mini" 또는 "qwen3:4b")
 * @param temperature    호출 시 사용한 temperature
 * @param promptTokens   prompt 토큰 수
 * @param completionTokens completion 토큰 수
 * @param latencyMs      호출 지연 시간(밀리초)
 * @param sourceIds      RAG로 가져온 자료 ID 목록(추적용)
 * @param metadata       자유 형식 메타(요청 별 추가 정보)
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record AuditLogEntry(
        String correlationId,
        LocalDateTime timestamp,
        String userId,
        String requestIp,
        String endpoint,
        String maskedPrompt,
        String maskedResponse,
        String model,
        double temperature,
        long promptTokens,
        long completionTokens,
        long latencyMs,
        java.util.List<String> sourceIds,
        Map<String, String> metadata
) {

    /** 토큰 비용을 단순 환산한다. 모델별 단가는 외부 매핑 테이블로 둠. */
    public long totalTokens() {
        return promptTokens + completionTokens;
    }
}
