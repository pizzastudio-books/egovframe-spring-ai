package egovframework.springai.agent.tools;

import egovframework.springai.agent.auth.EgovUserContextHolder;
import egovframework.springai.agent.auth.ToolPermission;
import egovframework.springai.agent.domain.BudgetSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * eGovFrame 예산관리 공통컴포넌트(또는 디지털예산회계시스템 dBrain) 조회 도구.
 *
 * <p>본 챕터는 학습용 Mock 데이터셋. 운영 도입 시 메서드 본문을 eGov 표준 DAO/
 * RestClient로 교체.
 *
 * <p>본 도구는 {@link ToolPermission#BUDGET_READ} 권한이 있는 사용자만 호출 가능.
 * 일반 직원 계정으로는 호출 시 {@link egovframework.springai.agent.auth.ToolAccessDeniedException}
 * 발생 — LLM은 이 예외를 받아 자연스럽게 "권한이 부족하다"고 응답한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Component
@RequiredArgsConstructor
public class BudgetTools {

    private final EgovUserContextHolder userContext;
    private final ToolInvocationAuditor auditor;

    /** 학습용 Mock 데이터셋 — 부서 코드 → 최신 회계연도 예산 요약. */
    private static final Map<String, BudgetSummary> MOCK_BUDGET = Map.of(
            "DEPT_PLAN", new BudgetSummary("DEPT_PLAN", "정책기획관실", 2026,
                    1_200_000L, 720_000L, 0.60),
            "DEPT_IT",   new BudgetSummary("DEPT_IT",   "정보화담당관실", 2026,
                    3_500_000L, 2_660_000L, 0.76),
            "DEPT_HR",   new BudgetSummary("DEPT_HR",   "인사담당관실", 2026,
                    980_000L, 372_400L, 0.38),
            "DEPT_WELFARE", new BudgetSummary("DEPT_WELFARE", "복지정책과", 2026,
                    5_800_000L, 4_408_000L, 0.76)
    );

    /**
     * 단일 부서의 최신 예산 집행 요약을 조회한다.
     */
    @Tool(description = """
            특정 부서의 최신 회계연도 예산 배정·집행액·집행률을 조회한다.
            예: '정보화담당관실의 올해 예산 집행률은?' → departmentCode='DEPT_IT'
            """)
    public BudgetSummary getBudgetSummary(
            @ToolParam(description = "부서 코드. 예: DEPT_PLAN, DEPT_IT, DEPT_HR, DEPT_WELFARE") String departmentCode
    ) {
        return auditor.audit("getBudgetSummary", ToolPermission.BUDGET_READ.name(),
                "departmentCode=" + departmentCode, () -> {
            userContext.requirePermission("getBudgetSummary", ToolPermission.BUDGET_READ);

            BudgetSummary summary = MOCK_BUDGET.get(departmentCode);
            if (summary == null) {
                throw new IllegalArgumentException(
                        "알 수 없는 부서 코드입니다. 유효한 코드: " + MOCK_BUDGET.keySet());
            }
            return summary;
        });
    }

    /**
     * 모든 부서의 예산 집행률을 한 번에 비교 조회한다.
     *
     * <p>"부서별로 어디가 가장 집행률이 낮아?" 같은 질의에 LLM이 본 도구를 호출한다.
     */
    @Tool(description = """
            전체 부서의 최신 회계연도 예산 집행률을 비교 조회한다.
            여러 부서를 비교하거나, 집행률 상하위 부서를 찾을 때 사용한다.
            """)
    public List<BudgetSummary> listAllBudgetSummaries() {
        return auditor.audit("listAllBudgetSummaries", ToolPermission.BUDGET_READ.name(),
                "(no-args)", () -> {
            userContext.requirePermission("listAllBudgetSummaries", ToolPermission.BUDGET_READ);
            return List.copyOf(MOCK_BUDGET.values());
        });
    }
}
