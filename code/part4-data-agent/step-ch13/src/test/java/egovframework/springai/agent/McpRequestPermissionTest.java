package egovframework.springai.agent;

import egovframework.springai.agent.auth.EgovUserContextHolder;
import egovframework.springai.agent.auth.ToolPermission;
import egovframework.springai.agent.auth.UserContextFilter;
import egovframework.springai.agent.mcp.McpAuthFilter;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/** McpAuthFilter와 UserContextFilter를 함께 통과한 요청의 권한을 검증한다. */
class McpRequestPermissionTest {

    private final EgovUserContextHolder userContext = new EgovUserContextHolder();
    private Boolean budgetAllowed;
    private boolean authEnabled = true;

    @Test
    @DisplayName("MCP 요청에는 토큰 권한을 적용한다")
    void appliesTokenPermission() throws Exception {
        call("/mcp/tools/call", "Bearer TOKEN_PLANNING", null);
        assertThat(budgetAllowed).isTrue();
    }

    @Test
    @DisplayName("MCP 요청의 X-User-Permissions 헤더는 무시한다")
    void ignoresPermissionHeader() throws Exception {
        call("/mcp/tools/call", "Bearer TOKEN_HR", "BUDGET_READ");
        assertThat(budgetAllowed).isFalse();
    }

    @Test
    @DisplayName("경로에 매개변수를 넣어도 토큰이 없으면 401을 반환한다")
    void rejectsPathParameterWithoutToken() throws Exception {
        MockHttpServletResponse response = call("/mcp;v=1/tools/call", null, "BUDGET_READ");
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(budgetAllowed).isNull();
    }

    @Test
    @DisplayName("토큰 인증을 끄면 MCP 요청에도 헤더 권한을 적용한다")
    void usesHeaderPermissionWhenAuthDisabled() throws Exception {
        authEnabled = false;
        call("/mcp/tools/call", null, "BUDGET_READ");
        assertThat(budgetAllowed).isTrue();
    }

    @Test
    @DisplayName("다른 API에는 기존 헤더 권한을 적용한다")
    void keepsHeaderPermissionForOtherApis() throws Exception {
        call("/api/v3/agent/ask", null, "BUDGET_READ");
        assertThat(budgetAllowed).isTrue();
    }

    private MockHttpServletResponse call(String uri, String authorization, String permissions) throws Exception {
        McpAuthFilter mcpAuthFilter = new McpAuthFilter(userContext);
        ReflectionTestUtils.setField(mcpAuthFilter, "authEnabled", authEnabled);

        UserContextFilter userContextFilter = new UserContextFilter(userContext);
        ReflectionTestUtils.setField(userContextFilter, "mcpAuthEnabled", authEnabled);

        MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
        request.setServletPath(uri.replaceAll(";[^/]*", ""));   // 톰캣과 같이 경로 매개변수를 제외
        if (authorization != null) request.addHeader("Authorization", authorization);
        if (permissions != null) request.addHeader("X-User-Permissions", permissions);

        HttpServlet endpoint = new HttpServlet() {
            @Override
            protected void service(HttpServletRequest req, HttpServletResponse res) {
                budgetAllowed = userContext.hasPermission(ToolPermission.BUDGET_READ);
            }
        };
        MockHttpServletResponse response = new MockHttpServletResponse();
        new MockFilterChain(endpoint, mcpAuthFilter, userContextFilter)
                .doFilter(request, response);
        return response;
    }
}
