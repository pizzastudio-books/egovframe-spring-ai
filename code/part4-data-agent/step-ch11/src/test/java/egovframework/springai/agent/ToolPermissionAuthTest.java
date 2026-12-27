package egovframework.springai.agent;

import egovframework.springai.agent.auth.EgovUserContextHolder;
import egovframework.springai.agent.auth.ToolAccessDeniedException;
import egovframework.springai.agent.auth.ToolPermission;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 도구 권한 컨트롤러 + ThreadLocal 컨텍스트 동작 검증.
 *
 * <p>본 테스트는 LLM 호출 없이 권한 매트릭스 자체만 다룬다.
 */
class ToolPermissionAuthTest {

    private final EgovUserContextHolder userContext = new EgovUserContextHolder();

    @AfterEach
    void tearDown() {
        userContext.clear();
    }

    @Test
    @DisplayName("권한 보유시 requirePermission이 통과한다")
    void requirePermissionPassesWhenGranted() {
        userContext.bind("gimjuim", EnumSet.of(ToolPermission.BUDGET_READ));
        userContext.requirePermission("getBudgetSummary", ToolPermission.BUDGET_READ);
        assertThat(userContext.hasPermission(ToolPermission.BUDGET_READ)).isTrue();
    }

    @Test
    @DisplayName("권한 없을시 ToolAccessDeniedException")
    void throwsToolAccessDeniedWhenPermissionMissing() {
        userContext.bind("anonymous", EnumSet.noneOf(ToolPermission.class));
        assertThatThrownBy(() ->
                userContext.requirePermission("getBudgetSummary", ToolPermission.BUDGET_READ))
                .isInstanceOf(ToolAccessDeniedException.class)
                .hasMessageContaining("BUDGET_READ")
                .hasMessageContaining("anonymous");
    }

    @Test
    @DisplayName("clear 후에는 권한이 초기화된다")
    void clearResetsPermissions() {
        userContext.bind("gimjuim", EnumSet.of(ToolPermission.BUDGET_READ));
        userContext.clear();
        assertThat(userContext.hasPermission(ToolPermission.BUDGET_READ)).isFalse();
        assertThat(userContext.currentUserId()).isEqualTo("anonymous");
    }
}
