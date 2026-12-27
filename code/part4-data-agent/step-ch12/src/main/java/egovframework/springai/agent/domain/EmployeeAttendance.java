package egovframework.springai.agent.domain;

/**
 * 직원 1인의 월별 복무 집계.
 *
 * <p>실 운영의 eGovFrame 복무관리 컴포넌트는 일자별 출퇴근, 연차, 외출까지 노출하지만,
 * 본 도구는 LLM 응답에 충분한 월별 집계 수준으로만 노출한다. 일자별 노출은 PII
 * 정밀도가 너무 높다.
 *
 * @param employeeCode    직원 코드(개인정보 보호: 사번 마지막 4자리)
 * @param departmentCode  소속 부서 코드
 * @param yearMonth       YYYY-MM
 * @param attendedDays    출근일 수
 * @param annualLeaveDays 연차 사용일 수
 * @param sickLeaveDays   병가 일수
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record EmployeeAttendance(
        String employeeCode,
        String departmentCode,
        String yearMonth,
        int attendedDays,
        int annualLeaveDays,
        int sickLeaveDays
) {
}
