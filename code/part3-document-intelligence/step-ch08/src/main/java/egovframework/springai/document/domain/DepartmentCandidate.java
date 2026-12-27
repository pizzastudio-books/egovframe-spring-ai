package egovframework.springai.document.domain;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;

/**
 * LLM이 추천한 담당 부서 후보 1건.
 *
 * <p>본 챕터의 응답은 "단일 부서 확정"이 아니라 <strong>후보 목록</strong>이다.
 * 이렇게 두는 이유는 운영 경험상 자명하다 — LLM의 단일 부서 결정은 책임 모호한
 * 사안에서 신뢰도가 떨어진다. 후보 2~3개와 그 근거(reason)를 함께 노출하면
 * 사람 담당자가 최종 결정하기 쉽다.
 *
 * <p>1부 4장 {@code Department} enum과 의도적으로 차별화한다. 시민 민원은 부서
 * 라벨이 비교적 좁은 반면, 공문은 부서가 매우 다양해서 enum으로 좁히면 LLM이
 * "기타"로 도망간다. 따라서 본 도메인은 자유 문자열로 두고, 검증은 응답을 받은
 * 후 컨트롤러·서비스 계층에서 별도 확인한다.
 *
 * @param departmentName 부서명 (예: "정보화담당관실", "감사관실")
 * @param reason         이 부서가 후보인 이유(한 줄 설명)
 * @param confidence     0.0~1.0 신뢰도
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record DepartmentCandidate(

        @NotBlank(message = "departmentName은 필수입니다.")
        String departmentName,

        @NotBlank(message = "reason은 필수입니다.")
        String reason,

        @DecimalMin(value = "0.0", message = "confidence는 0.0 이상이어야 합니다.")
        @DecimalMax(value = "1.0", message = "confidence는 1.0 이하여야 합니다.")
        double confidence
) {
}
