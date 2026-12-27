package egovframework.springai.agent;

import egovframework.springai.agent.react.EgovReactAgentServiceImpl;
import egovframework.springai.agent.react.ReactDecisionLog;
import egovframework.springai.agent.react.ReactProperties;
import egovframework.springai.minwon.config.EgovMinwonProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.ai.chat.client.ChatClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 오류가 발생한 요청에서도 트레이스를 회수하는지 검증한다. */
class EgovReactAgentServiceTest {

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    @DisplayName("LLM 통신 오류가 발생해도 트레이스를 메모리에 남기지 않는다")
    void drainsTraceWhenChatClientFails() {
        ReactDecisionLog decisionLog = new ReactDecisionLog();
        ChatClient chatClient = mock(ChatClient.class);
        when(chatClient.prompt()).thenAnswer(invocation -> {
            decisionLog.append("req-1", "getBudgetSummary", "{}", "결과", true, 5);
            throw new IllegalStateException("LLM 통신 오류");
        });
        MDC.put("correlationId", "req-1");
        var service = new EgovReactAgentServiceImpl(
                chatClient, decisionLog, new ReactProperties(), new EgovMinwonProperties());

        assertThatThrownBy(() -> service.ask("예산 집행률은?")).isInstanceOf(IllegalStateException.class);
        assertThat(decisionLog.currentStepCount("req-1")).isZero();
    }
}
