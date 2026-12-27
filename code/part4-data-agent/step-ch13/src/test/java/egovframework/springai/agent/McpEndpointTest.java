package egovframework.springai.agent;

import egovframework.springai.agent.auth.EgovUserContextHolder;
import egovframework.springai.agent.auth.UserContextFilter;
import egovframework.springai.agent.mcp.McpAuthFilter;
import egovframework.springai.agent.mcp.McpServerController;
import egovframework.springai.agent.mcp.McpToolRegistry;
import egovframework.springai.agent.react.ReactDecisionLog;
import egovframework.springai.agent.react.ReactProperties;
import egovframework.springai.agent.react.ReactTraceCleanupFilter;
import egovframework.springai.agent.tools.BudgetTools;
import egovframework.springai.agent.tools.HrTools;
import egovframework.springai.agent.tools.PublicDataTools;
import egovframework.springai.agent.tools.ToolInvocationAuditor;
import egovframework.springai.document.governance.AuditLogStore;
import egovframework.springai.document.governance.CorrelationIdFilter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.DispatcherServletAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.HttpEncodingAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.ServletWebServerFactoryAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

/** 내장 톰캣에서 MCP 엔드포인트를 호출한다. Redis와 LLM은 사용하지 않는다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {
        McpServerController.class, McpToolRegistry.class, McpAuthFilter.class,
        UserContextFilter.class, EgovUserContextHolder.class, CorrelationIdFilter.class,
        BudgetTools.class, HrTools.class, PublicDataTools.class,
        ToolInvocationAuditor.class, ReactDecisionLog.class, ReactProperties.class,
        ReactTraceCleanupFilter.class
})
@ImportAutoConfiguration({
        PropertyPlaceholderAutoConfiguration.class,
        ServletWebServerFactoryAutoConfiguration.class, DispatcherServletAutoConfiguration.class,
        WebMvcAutoConfiguration.class, HttpEncodingAutoConfiguration.class,
        HttpMessageConvertersAutoConfiguration.class, JacksonAutoConfiguration.class
})
class McpEndpointTest {

    private static final String BUDGET_CALL =
            "{\"name\": \"getBudgetSummary\", \"arguments\": {\"departmentCode\": \"DEPT_IT\"}}";

    @LocalServerPort
    private int port;

    @MockitoSpyBean
    private ReactDecisionLog decisionLog;

    @MockitoBean
    private AuditLogStore auditLogStore;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    @DisplayName("등록된 토큰으로 도구 5개를 조회한다")
    void listsTools() throws Exception {
        var response = send("GET", "/mcp/tools/list", "TOKEN_PLANNING", null, null);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"count\":5");
    }

    @Test
    @DisplayName("예산 권한이 있는 토큰으로 예산을 조회한다")
    void callsBudgetTool() throws Exception {
        var response = send("POST", "/mcp/tools/call", "TOKEN_PLANNING", null, BUDGET_CALL);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("정보화담당관실").contains("\"success\":true");
    }

    @Test
    @DisplayName("예산 권한이 없는 토큰은 권한 헤더를 추가해도 403을 받는다")
    void rejectsTokenWithoutPermission() throws Exception {
        var response = send("POST", "/mcp/tools/call", "TOKEN_HR", "BUDGET_READ", BUDGET_CALL);
        assertThat(response.statusCode()).isEqualTo(403);
    }

    @Test
    @DisplayName("토큰이 없거나 등록되지 않은 토큰이면 401과 한국어 안내를 반환한다")
    void rejectsUnknownToken() throws Exception {
        assertThat(send("GET", "/mcp/tools/list", null, null, null).statusCode()).isEqualTo(401);
        var response = send("GET", "/mcp/tools/list", "NOPE", null, null);
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.body()).contains("등록되지 않은 토큰입니다.");
    }

    @Test
    @DisplayName("경로 매개변수로 토큰 검사를 우회할 수 없다")
    void rejectsPathParameterBypass() throws Exception {
        var response = send("POST", "/mcp;v=1/tools/call", null, "BUDGET_READ", BUDGET_CALL);
        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    @DisplayName("요청이 끝나면 도구 호출 트레이스를 메모리에 남기지 않는다")
    void clearsTraceAfterRequest() throws Exception {
        var response = send("POST", "/mcp/tools/call", "TOKEN_PLANNING", null, BUDGET_CALL);
        assertThat(response.statusCode()).isEqualTo(200);
        String correlationId = response.headers().firstValue(CorrelationIdFilter.HEADER).orElseThrow();
        verify(decisionLog).append(eq(correlationId), eq("getBudgetSummary"), any(), any(), eq(true), anyLong());
        assertThat(decisionLog.currentStepCount(correlationId)).isZero();
    }

    @Test
    @DisplayName("상태 확인은 토큰 없이 호출한다")
    void healthNeedsNoToken() throws Exception {
        assertThat(send("GET", "/mcp/health", null, null, null).statusCode()).isEqualTo(200);
    }

    private HttpResponse<String> send(String method, String path, String token,
                                      String permissions, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (permissions != null) request.header("X-User-Permissions", permissions);
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
