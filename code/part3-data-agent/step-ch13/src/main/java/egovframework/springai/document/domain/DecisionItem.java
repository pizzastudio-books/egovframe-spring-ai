package egovframework.springai.document.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 공문 본문에서 추출한 결정사항 1건.
 *
 * <p>"결정사항"이란 본 부서가 무엇을 해야 하는지 또는 무엇이 결정되었는지를
 * 한 줄로 정리한 항목이다. 일선 공무원이 공문을 열자마자 가장 먼저 찾는 정보다.
 *
 * <p>예시:
 * <ul>
 *   <li>"개인정보 영향평가서 제출 (시한 2026-06-30까지)"</li>
 *   <li>"감사관 현장 점검 일정 협의 회신"</li>
 *   <li>"신규 시스템 도입 시 본 가이드 적용"</li>
 * </ul>
 *
 * <p>{@code dueDate}는 LLM이 본문에서 "~까지", "~이내" 같은 시한 표현을 찾아
 * 채운다. 본문에 시한이 없으면 null이다.
 *
 * @param description 한 줄 설명
 * @param dueDate     시한이 본문에 명시되어 있으면 ISO 날짜(YYYY-MM-DD), 없으면 null
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record DecisionItem(

        @NotBlank(message = "description은 필수입니다.")
        @Size(max = 200, message = "description은 200자 이내여야 합니다.")
        String description,

        String dueDate
) {
}
