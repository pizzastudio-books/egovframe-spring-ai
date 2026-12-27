package egovframework.springai.document.batch;

import java.time.LocalDateTime;

/**
 * 분석에 실패한 공문 1건의 격리 정보(DLQ 엔트리).
 *
 * <p>DLQ(Dead Letter Queue)는 이 장에서 다음 책임을 진다.
 * <ol>
 *   <li>실패한 공문의 documentId를 보존해 재시도 대상으로 모은다.</li>
 *   <li>실패 시점, 실패 사유, 재시도 횟수를 기록해 패턴 분석에 활용한다.</li>
 *   <li>운영자가 수동으로 재처리를 트리거할 진입점을 제공한다.</li>
 * </ol>
 *
 * @param documentId 실패 공문 식별자
 * @param reason     실패 사유: DocumentAnalysisException 메시지의 앞 200자
 * @param attempts   재시도 횟수 (서비스 내부 재시도 + DLQ 재투입 모두 누계)
 * @param failedAt   실패 시각
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record DeadLetterEntry(
        String documentId,
        String reason,
        int attempts,
        LocalDateTime failedAt
) {
}
