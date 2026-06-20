package egovframework.springai.document.governance;

import egovframework.springai.document.domain.DocumentCategory;
import egovframework.springai.document.domain.OfficialDocument;
import egovframework.springai.document.domain.ReplyType;

/**
 * 평가용 정답셋 1건.
 *
 * <p>현실에서 LLM 평가는 다음 한 줄로 시작한다 — **"우리가 인정하는 정답이 무엇인가?"**
 * RAGAS·deepeval 같은 자동 평가 도구도 결국 본 record와 같은 정답셋이 있어야 한다.
 * 본 챕터는 자동 평가 도입 전에 수동 정답셋을 운영 자산으로 쌓는 패턴을 시연한다.
 *
 * <p>필드는 의도적으로 단순화했다. {@code expectedCategory}, {@code expectedReplyType}
 * 두 필드만으로도 운영 도입 시 가장 흔한 오분류를 거른다. 더 세밀한 필드(요약 품질,
 * 결정사항 정확도)는 본 챕터 범위 밖.
 *
 * @param document          입력 공문
 * @param expectedCategory  운영자가 검증한 정답 카테고리
 * @param expectedReplyType 운영자가 검증한 정답 회신유형
 * @param notes             채점자 메모(왜 이 정답인지)
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record GroundTruthEntry(
        OfficialDocument document,
        DocumentCategory expectedCategory,
        ReplyType expectedReplyType,
        String notes
) {
}
