package egovframework.springai.agent;

import egovframework.springai.agent.auth.ToolPermission;
import egovframework.springai.agent.mcp.McpAuthFilter;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * MCP 토큰 매핑 정적 검증.
 *
 * <p>본 테스트는 학습용 정적 매핑이 의도한 권한을 부여하는지 확인한다.
 * 실제 인증 흐름(요청, 응답 처리)은 통합 테스트가 자연스럽다.
 */
class McpAuthFilterTest {

    @Test
    @DisplayName("정적 토큰 매핑은 의도한 권한을 부여한다")
    void staticTokenMappingGrantsIntendedPermissions() {
        var map = McpAuthFilter.staticTokenMap();

        Set<ToolPermission> planning = map.get("TOKEN_PLANNING");
        assertThat(planning)
                .contains(ToolPermission.PUBLIC_DATA_READ,
                        ToolPermission.BUDGET_READ,
                        ToolPermission.POLICY_ANALYTICS_READ)
                .doesNotContain(ToolPermission.HR_READ);

        Set<ToolPermission> hr = map.get("TOKEN_HR");
        assertThat(hr).containsExactlyInAnyOrder(
                ToolPermission.HR_READ, ToolPermission.ATTENDANCE_READ);

        Set<ToolPermission> publicOnly = map.get("TOKEN_PUBLIC");
        assertThat(publicOnly).containsExactly(ToolPermission.PUBLIC_DATA_READ);
    }
}
