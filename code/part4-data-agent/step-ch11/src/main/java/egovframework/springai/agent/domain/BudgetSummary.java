package egovframework.springai.agent.domain;

/**
 * 부서별, 연도별 예산 집행 요약.
 *
 * <p>본 record는 도구 메서드의 반환 타입이다. Spring AI는 반환 타입을 JSON으로
 * 직렬화하여 LLM에게 전달하므로, 필드 이름을 한국어가 아닌 영어로 두는 편이
 * LLM의 후속 추론 안정성에 유리하다(영어 학습 비중이 높은 모델 기준).
 *
 * <p>예산 단위는 천원. 공공기관 예산서 표준이 천원 단위라 그대로 따른다.
 *
 * @param departmentCode  부서 코드 (예: "DEPT_PLAN", "DEPT_IT")
 * @param departmentName  부서명 (LLM 응답에 그대로 노출)
 * @param fiscalYear      회계연도 (YYYY)
 * @param totalBudgetKrw  배정 예산 (천원)
 * @param executedKrw     집행액 (천원)
 * @param executionRate   집행률 (0.0~1.0)
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record BudgetSummary(
        String departmentCode,
        String departmentName,
        int fiscalYear,
        long totalBudgetKrw,
        long executedKrw,
        double executionRate
) {
}
