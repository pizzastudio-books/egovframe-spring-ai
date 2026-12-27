package egovframework.springai.agent.config;

import egovframework.springai.agent.tools.BudgetTools;
import egovframework.springai.agent.tools.HrTools;
import egovframework.springai.agent.tools.PublicDataTools;
import egovframework.springai.minwon.advisor.AuditLogAdvisor;
import egovframework.springai.minwon.advisor.PiiMaskAdvisor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 11장: Tool Calling을 위한 ChatClient 빈 설정.
 *
 * <p>2, 3부에서 만든 ChatClient들과 본 빈의 차이점은 두 가지다:
 * {@code .defaultTools(...)}로 도구 객체를 등록하고, 기본 옵션을
 * {@code ToolCallingChatOptions}로 지정한다.
 *
 * <p>Spring AI 1.0.x의 {@code .defaultTools(Object... toolObjects)}는
 * 객체 안의 {@code @Tool} 어노테이션 메서드를 자동으로 발견하여 ToolCallback으로
 * 등록한다. 이 메서드 호출 시 LLM이 "이 도구 호출이 필요하다"고 판단하면
 * Spring AI 런타임이 해당 메서드를 실제로 호출하고, 결과를 LLM에 회신해 응답을
 * 이어 받는다.
 *
 * <p>이 장의 단계는 <strong>단일 라운드 도구 호출</strong>이다. LLM이 한 번 도구를
 * 부르고, 받은 결과로 최종 응답을 만든다. 12장에서 다중 라운드(ReAct)로 확장한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Configuration
public class AgentChatClientConfig {

    /**
     * 행정 에이전트 전용 ChatClient.
     *
     * <p>temperature는 0.2로 두었다. 도구 호출 결정은 결정적이어야 하지만, 최종
     * 응답 단계의 자연스러움도 필요하기 때문에 분석용 0.0과 답신용 0.4의 중간.
     */
    @Bean
    @Qualifier("agentChatClient")
    public ChatClient agentChatClient(ChatClient.Builder builder,
                                      PublicDataTools publicDataTools,
                                      BudgetTools budgetTools,
                                      HrTools hrTools,
                                      PiiMaskAdvisor piiMaskAdvisor,
                                      AuditLogAdvisor auditLogAdvisor) {
        // 일반 ChatOptions를 지정하면 Spring AI 1.0.8은 등록한 도구를 요청에서 제외한다
        ToolCallingChatOptions agentOptions = ToolCallingChatOptions.builder()
                .temperature(0.2)
                .build();

        return builder
                .defaultOptions(agentOptions)
                .defaultAdvisors(piiMaskAdvisor, auditLogAdvisor)
                .defaultTools(publicDataTools, budgetTools, hrTools)
                .build();
    }
}
