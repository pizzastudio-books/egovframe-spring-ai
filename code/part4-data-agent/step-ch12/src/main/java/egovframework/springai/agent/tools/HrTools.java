package egovframework.springai.agent.tools;

import egovframework.springai.agent.auth.EgovUserContextHolder;
import egovframework.springai.agent.auth.ToolPermission;
import egovframework.springai.agent.domain.EmployeeAttendance;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * eGovFrame 인사·복무 공통컴포넌트 조회 도구.
 *
 * <p>본 챕터는 학습용 Mock. 운영 도입 시 인사관리·복무관리 컴포넌트 DAO 호출로
 * 교체. 본 도구는 {@link ToolPermission#HR_READ}·{@link ToolPermission#ATTENDANCE_READ}
 * 두 권한이 메서드별로 다르게 요구된다 — 도구 메서드 1개당 권한 1개를 유지하는 편이
 * 감사 추적이 명확하다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Component
@RequiredArgsConstructor
public class HrTools {

    private final EgovUserContextHolder userContext;
    private final ToolInvocationAuditor auditor;

    private static final Map<String, EmployeeAttendance> MOCK_ATTENDANCE = Map.of(
            "EMP_1234", new EmployeeAttendance("EMP_1234", "DEPT_IT", "2026-04",
                    20, 1, 0),
            "EMP_5678", new EmployeeAttendance("EMP_5678", "DEPT_IT", "2026-04",
                    18, 2, 1),
            "EMP_9012", new EmployeeAttendance("EMP_9012", "DEPT_PLAN", "2026-04",
                    21, 0, 0)
    );

    /**
     * 직원 1인의 특정 월 복무 집계 조회.
     */
    @Tool(description = """
            특정 직원의 월별 복무 집계(출근일·연차·병가)를 조회한다.
            예: '이번 달 김주임 복무는?' → employeeCode='EMP_1234', yearMonth='2026-04'
            """)
    public EmployeeAttendance getAttendance(
            @ToolParam(description = "직원 코드. 예: EMP_1234") String employeeCode,
            @ToolParam(description = "YYYY-MM 형식의 년월") String yearMonth
    ) {
        return auditor.audit("getAttendance", ToolPermission.ATTENDANCE_READ.name(),
                "employeeCode=" + employeeCode + ",yearMonth=" + yearMonth, () -> {
            userContext.requirePermission("getAttendance", ToolPermission.ATTENDANCE_READ);

            EmployeeAttendance found = MOCK_ATTENDANCE.get(employeeCode);
            if (found == null) {
                throw new IllegalArgumentException(
                        "알 수 없는 직원 코드입니다: " + employeeCode);
            }
            // 본 챕터는 Mock이라 yearMonth는 단순 무시. 운영 도입 시 본문 교체.
            return found;
        });
    }

    /**
     * 부서별 직원 명단 + 복무 집계 일괄 조회. HR_READ 권한 필요.
     *
     * <p>HR_READ가 더 강한 권한이라 ATTENDANCE_READ를 자동 포함하지 않는다 —
     * 권한 코드를 명시적으로 둠으로써 사고를 줄인다.
     */
    @Tool(description = """
            특정 부서 직원 전체의 월별 복무 집계를 조회한다.
            예: '정보화담당관실 이번 달 복무 현황' → departmentCode='DEPT_IT', yearMonth='2026-04'
            """)
    public List<EmployeeAttendance> listDepartmentAttendance(
            @ToolParam(description = "부서 코드") String departmentCode,
            @ToolParam(description = "YYYY-MM 형식의 년월") String yearMonth
    ) {
        return auditor.audit("listDepartmentAttendance", ToolPermission.HR_READ.name(),
                "departmentCode=" + departmentCode + ",yearMonth=" + yearMonth, () -> {
            userContext.requirePermission("listDepartmentAttendance", ToolPermission.HR_READ);

            return MOCK_ATTENDANCE.values().stream()
                    .filter(a -> a.departmentCode().equals(departmentCode))
                    .toList();
        });
    }
}
