package egovframework.springai.minwon.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 4장 ChatClient 빈 등록 설정.
 *
 * <p>3장 대비 변경의 핵심: <strong>분류 전용 세 번째 ChatClient</strong>를 추가한다.
 * 시민용·민원관용은 대화 톤이 핵심이지만, 분류용은 다음과 같이 책임이 완전히 다르다.
 * <ul>
 *   <li>응답이 자연어가 아니라 JSON 객체여야 한다.</li>
 *   <li>다양성(temperature 높음)은 적이다 — 같은 본문엔 같은 분류가 나와야 한다.</li>
 *   <li>응답 길이가 제한적이다 — 분류 객체 외 텍스트는 모두 노이즈.</li>
 * </ul>
 *
 * <p>분류용 ChatClient는 {@code temperature: 0.0}을 명시적으로 부여한다.
 * 동일 모델·동일 본문에 대해 가능한 한 결정론적 응답을 받기 위함이다.
 * 다른 두 ChatClient는 {@code application-*.yml}의 글로벌 temperature를 사용한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Configuration
public class EgovChatClientConfig {

    /**
     * 시민 페르소나 전용 ChatClient. 3장과 동일.
     */
    @Bean
    @Qualifier("citizenChatClient")
    public ChatClient citizenChatClient(ChatClient.Builder builder) {
        return builder.build();
    }

    /**
     * 민원관(공무원) 페르소나 전용 ChatClient. 3장과 동일.
     */
    @Bean
    @Qualifier("officerChatClient")
    public ChatClient officerChatClient(ChatClient.Builder builder) {
        return builder.build();
    }

    /**
     * 4장에서 추가된 분류 전용 ChatClient.
     *
     * <p>{@code ChatClient.Builder}의 {@code defaultOptions}는 ChatModel별 옵션
     * 클래스를 받는다. OpenAI에서는 {@code OpenAiChatOptions}, Ollama에서는
     * {@code OllamaOptions}다. 본 챕터는 단일 모델 가정으로 단순화하고,
     * 옵션의 본질인 {@code temperature}만 코드에서 명시한다.
     *
     * <p>최종 옵션 합산:
     * <ol>
     *   <li>{@code application-dev.yml}의 글로벌 temperature (0.3)</li>
     *   <li>본 빈의 {@code defaultOptions} (0.0) — 위 값을 덮어씀</li>
     *   <li>호출 시점의 {@code .options(...)} (지정 안 함)</li>
     * </ol>
     * 즉 분류 ChatClient는 실제로 {@code temperature=0.0}으로 호출된다.
     *
     * <p>본 챕터는 옵션 객체를 별도 빈으로 분리하지 않고 builder 자리에서 직접
     * 만든다. ChatOptions의 사업자별 분기는 14장 Spring AI 2.0에서 본격 다룬다.
     */
    @Bean
    @Qualifier("classifierChatClient")
    public ChatClient classifierChatClient(ChatClient.Builder builder) {
        // Spring AI 1.0.x: ChatOptions.builder()로 사업자 무관 공통 옵션 빌더를
        // 받는다. OpenAI/Ollama 어느 쪽이 활성화돼 있어도 temperature는 통한다.
        ChatOptions classifyOptions = ChatOptions.builder()
                .temperature(0.0)
                .build();

        return builder
                .defaultOptions(classifyOptions)
                .build();
    }
}
