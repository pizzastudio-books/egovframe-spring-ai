package egovframework.springai.agent;

import com.sun.net.httpserver.HttpServer;
import egovframework.springai.agent.auth.EgovUserContextHolder;
import egovframework.springai.agent.auth.ToolPermission;
import egovframework.springai.agent.config.AgentChatClientConfig;
import egovframework.springai.agent.react.ReactDecisionLog;
import egovframework.springai.agent.react.ReactProperties;
import egovframework.springai.agent.tools.BudgetTools;
import egovframework.springai.agent.tools.HrTools;
import egovframework.springai.agent.tools.PublicDataTools;
import egovframework.springai.agent.tools.ToolInvocationAuditor;
import egovframework.springai.document.governance.AuditLogStore;
import egovframework.springai.minwon.advisor.AuditLogAdvisor;
import egovframework.springai.minwon.advisor.PiiMaskAdvisor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** 등록한 도구의 전달과 실행을 OpenAI 응답 형식의 로컬 서버로 검증한다. 외부 LLM은 호출하지 않는다. */
class AgentToolCallingTest {

    private static final String TOOL_CALL = """
            {"id":"1","object":"chat.completion","created":1,"model":"test","choices":[{"index":0,
            "message":{"role":"assistant","content":null,"tool_calls":[{"id":"call_1","type":"function",
            "function":{"name":"getBudgetSummary","arguments":"{\\"departmentCode\\":\\"DEPT_IT\\"}"}}]},
            "finish_reason":"tool_calls"}],
            "usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}""";
    private static final String ANSWER = """
            {"id":"2","object":"chat.completion","created":1,"model":"test","choices":[{"index":0,
            "message":{"role":"assistant","content":"조회했습니다."},"finish_reason":"stop"}],
            "usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}""";

    private final List<String> requests = new CopyOnWriteArrayList<>();
    private final EgovUserContextHolder userContext = new EgovUserContextHolder();
    private final ReactDecisionLog decisionLog = new ReactDecisionLog();
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            requests.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = (requests.size() == 1 ? TOOL_CALL : ANSWER).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
        userContext.clear();
        MDC.remove("correlationId");
    }

    @Test
    @DisplayName("도구 5개를 LLM에 전달하고 호출 결과를 다시 보낸다")
    void sendsToolsAndReturnsResult() {
        userContext.bind("kim", Set.of(ToolPermission.BUDGET_READ));
        MDC.put("correlationId", "test-id");
        decisionLog.start("test-id");

        String answer = agentChatClient().prompt().user("정보화담당관실 집행률은?").call().content();

        assertThat(answer).isEqualTo("조회했습니다.");
        assertThat(requests).hasSize(2);
        assertThat(requests.get(0)).contains("\"name\":\"searchPublicIndicator\"", "\"name\":\"getBudgetSummary\"", "\"name\":\"listAllBudgetSummaries\"",
                "\"name\":\"getAttendance\"", "\"name\":\"listDepartmentAttendance\"");
        assertThat(requests.get(1)).contains("\"role\":\"tool\"", "executionRate");
        assertThat(decisionLog.currentStepCount("test-id")).isEqualTo(1);
    }

    private ChatClient agentChatClient() {
        ToolInvocationAuditor auditor = new ToolInvocationAuditor(mock(AuditLogStore.class), userContext,
                decisionLog, new ReactProperties());
        OpenAiChatModel model = OpenAiChatModel.builder()
                .openAiApi(OpenAiApi.builder()
                        .baseUrl("http://localhost:" + server.getAddress().getPort())
                        .apiKey("test")
                        .build())
                .defaultOptions(OpenAiChatOptions.builder().model("test").build())
                .build();
        return new AgentChatClientConfig().agentChatClient(ChatClient.builder(model),
                new PublicDataTools(userContext, auditor), new BudgetTools(userContext, auditor),
                new HrTools(userContext, auditor), new PiiMaskAdvisor(), new AuditLogAdvisor());
    }
}
