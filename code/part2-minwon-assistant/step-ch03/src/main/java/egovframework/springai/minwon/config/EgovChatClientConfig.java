package egovframework.springai.minwon.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 3장 ChatClient 빈 등록 설정.
 *
 * <p>2장 대비 변경의 핵심:
 * <ul>
 *   <li>단일 ChatClient → <strong>두 개의 ChatClient</strong> (시민용·민원관용)</li>
 *   <li>{@code defaultSystem(...)}에 단순 문자열 → <strong>비워 둠</strong>
 *       (시스템 메시지는 {@link egovframework.springai.minwon.prompt.MinwonPromptTemplates}로
 *        호출 시점에 동적으로 만든다)</li>
 * </ul>
 *
 * <p>왜 두 개의 ChatClient 빈인가? <br>
 * Spring AI 1.0.x에서 {@code ChatClient}는 immutable 빌더 패턴이다.
 * {@code defaultSystem}을 한 번 설정하면 빈 라이프사이클 동안 바뀌지 않는다.
 * 페르소나마다 다른 기본 옵션·다른 Advisor를 누적하려면 ChatClient를 별도 빈으로
 * 분리하는 게 가장 명확하다.
 *
 * <p>두 ChatClient 모두 <em>동일한 ChatModel</em>을 사용한다 — 즉 OpenAI 키가 있는
 * dev 프로파일에서는 둘 다 OpenAI를, airgap 프로파일에서는 둘 다 Ollama를 호출한다.
 * 모델 자체의 분기는 2장에서 이미 끝났고, 본 챕터의 분기 축은 "페르소나"다.
 *
 * <p>본 챕터는 {@code defaultSystem}을 두 빈 모두에서 비워 둔다.
 * {@link egovframework.springai.minwon.prompt.MinwonPromptTemplates}가 호출 시점에
 * {@code orgName}·{@code today} 같은 동적 변수를 채워야 하기 때문이다.
 * 5장에서 ChatMemory와 Advisor가 추가되면 두 빈의 차이가 더 명확해진다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Configuration
public class EgovChatClientConfig {

    /**
     * 시민 페르소나 전용 ChatClient.
     *
     * <p>현재는 단순히 {@code ChatClient.Builder}를 그대로 빌드한다. 다음 챕터에서
     * 이 빈에 {@code SafeGuardAdvisor}, {@code AuditLogAdvisor} 등이 누적되어
     * "시민 안전성 우선" ChatClient로 진화한다.
     *
     * @param builder Spring AI 자동 설정된 ChatClient.Builder (현재 활성 ChatModel 기준)
     * @return 시민 페르소나용 ChatClient 빈
     */
    @Bean
    @Qualifier("citizenChatClient")
    public ChatClient citizenChatClient(ChatClient.Builder builder) {
        return builder.build();
    }

    /**
     * 민원관(공무원) 페르소나 전용 ChatClient.
     *
     * <p>시민 ChatClient와 본질적으로 같은 ChatModel을 사용하지만, 5장부터
     * 다른 Advisor 체인이 붙는다. 예: 민원관용 ChatClient는 회신 초안의 모든
     * 출력을 감사 로그로 남기는 {@code OfficerAuditLogAdvisor}가 추가된다.
     *
     * @param builder Spring AI 자동 설정된 ChatClient.Builder
     * @return 민원관 페르소나용 ChatClient 빈
     */
    @Bean
    @Qualifier("officerChatClient")
    public ChatClient officerChatClient(ChatClient.Builder builder) {
        return builder.build();
    }
}
