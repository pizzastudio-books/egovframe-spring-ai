package egovframework.springai.document.domain;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 수신 공문에 대한 답신(회신문) 초안.
 *
 * <p>본 도메인은 LLM이 생성한 회신문 초안 + 메타 정보를 담는다. <strong>본 객체는
 * 시스템 자동으로 발송되지 않는다</strong> — 반드시 사람 담당자의 검토 단계를
 * 거쳐야 한다(Human-in-the-loop). 본 챕터의 사용자 검토 UI 패턴이 이 책의
 * 일관 원칙이다.
 *
 * <p>필드 구성 의도:
 * <ul>
 *   <li>{@code subject}, {@code body}는 LLM 생성 결과 — 검토자가 수정 가능</li>
 *   <li>{@code basedOnDocumentId}는 어느 공문에 대한 답신인지 추적 — 감사 필수</li>
 *   <li>{@code referencedSources}는 RAG로 가져온 내부 규정·과거 회신의 출처.
 *       7장의 Citation 패턴과 동일 — 답신 초안에도 근거 인용을 강제한다.</li>
 *   <li>{@code generatedAt}는 생성 시각 — 검토자가 며칠 묵힌 초안을 그대로
 *       발송하지 않도록 유효기간 판단의 근거가 된다.</li>
 * </ul>
 *
 * @param basedOnDocumentId 답신 대상 공문의 documentId
 * @param subject           회신문 제목
 * @param body              회신문 본문(공문 격식체)
 * @param referencedSources 답신 작성에 사용한 내부 자료 출처
 * @param generatedAt       생성 시각
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record ReplyDraft(
        String basedOnDocumentId,
        String subject,
        String body,
        List<ReferencedSource> referencedSources,
        LocalDateTime generatedAt
) {

    /**
     * 답신 초안 작성에 인용된 내부 자료 1건.
     *
     * <p>1부 7장의 Citation과 형태는 같지만, 의미가 다르다:
     * <ul>
     *   <li>7장 Citation: 시민에게 노출할 공식 출처</li>
     *   <li>본 ReferencedSource: 답신 검토자가 LLM의 근거를 추적할 운영용 출처</li>
     * </ul>
     */
    public record ReferencedSource(
            String sourceId,
            String title,
            String snippet
    ) {
    }
}
