package egovframework.springai.environment.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ChatClient 빈 등록 설정.
 *
 * <p>Spring AI 1.0.x의 자동 설정은 환경변수와 의존성에 따라 {@link ChatModel} 빈을
 * 1개 이상 후보로 등록한다. 본 프로젝트는 OpenAI/Ollama 스타터 두 개를 모두 의존하기에
 * 어떤 모델이 실제로 주입되는지가 프로파일·환경변수에 따라 달라진다.
 *
 * <ul>
 *   <li>{@code dev} 프로파일 + {@code OPENAI_API_KEY} 존재 → OpenAiChatModel 우선</li>
 *   <li>{@code airgap} 프로파일 또는 OpenAI 키 부재 → OllamaChatModel 사용</li>
 * </ul>
 *
 * <p>이렇게 자동 분기가 가능한 이유는 Spring AI의 각 스타터가
 * {@code @ConditionalOnProperty}로 자기 모델을 활성화하기 때문이다. {@code application-*.yml}
 * 파일을 분리해 명시적으로 통제한다.
 *
 * <p>본 클래스의 책임은 단순하다 — {@code ChatClient.Builder}를 받아 시스템 메시지
 * 한 줄을 기본값으로 부여한 {@link ChatClient} 빈을 반환한다. 다음 챕터부터
 * 이 빌더에 PromptTemplate·Advisor·Memory를 누적해 발전시킨다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Configuration
public class EgovChatClientConfig {

    /**
     * 본 서적 전체에서 재사용할 공통 시스템 메시지.
     *
     * <p>실제 운영에서는 챕터별·도메인별로 시스템 메시지를 다르게 설정한다.
     * 2장은 "동작 확인"이 목적이므로 가장 무난한 행정 보조원 페르소나를 부여한다.
     */
    private static final String DEFAULT_SYSTEM_PROMPT = """
            당신은 한국 공공기관 행정 업무를 보조하는 어시스턴트입니다.
            답변은 정확하고 보수적으로, 모르는 내용은 모른다고 답하세요.
            모든 답변은 한국어 존댓말로 작성합니다.
            """;

    /**
     * 단일 {@link ChatClient}를 빈으로 등록한다.
     *
     * <p>주의: 본 프로젝트는 의도적으로 하나의 ChatModel만 동시 활성화되도록
     * {@code application-*.yml}에서 통제한다. 만약 OpenAI/Ollama가 동시 활성화되면
     * Spring AI가 어떤 모델로 ChatClient를 만들지 모호해진다(BeanCreationException 발생).
     * 다중 모델 동시 사용 패턴은 14장(2.0 미리보기)에서 다룬다.
     *
     * @param builder Spring AI가 자동 등록한 ChatClient.Builder (현재 활성 ChatModel 기반)
     * @return 기본 시스템 메시지가 부여된 ChatClient
     */
    @Bean
    public ChatClient egovChatClient(ChatClient.Builder builder) {
        return builder
                .defaultSystem(DEFAULT_SYSTEM_PROMPT)
                .build();
    }
}
