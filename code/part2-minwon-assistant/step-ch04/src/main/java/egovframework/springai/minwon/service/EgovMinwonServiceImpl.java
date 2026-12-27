package egovframework.springai.minwon.service;

import egovframework.springai.minwon.config.EgovMinwonProperties;
import egovframework.springai.minwon.prompt.MinwonPersona;
import egovframework.springai.minwon.prompt.MinwonPromptTemplates;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;

/**
 * {@link EgovMinwonService}의 3장 구현체.
 *
 * <p>이 클래스의 책임은 다음 4단계의 직선 흐름이다.
 * <ol>
 *   <li>입력 검증: 빈 질문 차단</li>
 *   <li>시스템 메시지 렌더링: 페르소나, 기관명, 전화, 오늘 날짜를 PromptTemplate에 채움</li>
 *   <li>사용자 메시지 렌더링: 채널, 카테고리 메타 부착</li>
 *   <li>ChatClient 1회 호출: fluent {@code prompt → system → user → call → content}</li>
 * </ol>
 *
 * <p>2장 대비 본질적 차이는 두 가지다:
 * <ul>
 *   <li>2장: ChatClient의 {@code defaultSystem(...)}으로 시스템 메시지 고정.
 *       호출 시점에 변경 불가.</li>
 *   <li>3장: 시스템 메시지를 호출 시점마다 {@link MinwonPromptTemplates}로 렌더링.
 *       페르소나, 기관, 날짜 같은 동적 변수가 매 호출에 반영됨.</li>
 * </ul>
 *
 * <p>이 클래스는 인터페이스 1개를 통해 두 개의 ChatClient 빈을 모두 의존한다.
 * {@code @Qualifier}로 명확히 어느 빈을 받는지 명시한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Service("egovMinwonService")
public class EgovMinwonServiceImpl implements EgovMinwonService {

    private final ChatClient citizenChatClient;
    private final ChatClient officerChatClient;
    private final MinwonPromptTemplates promptTemplates;
    private final EgovMinwonProperties properties;

    /**
     * 명시적 생성자 주입.
     *
     * <p>Lombok {@code @RequiredArgsConstructor}로도 가능하지만, {@code @Qualifier}와
     * Lombok의 호환성이 미세하게 어긋나는 환경(이클립스 일부 버전)이 있어 본
     * 클래스는 손으로 작성한다. eGovFrame 표준 컨벤션에서도 명시적 주입이 권장된다.
     */
    public EgovMinwonServiceImpl(@Qualifier("citizenChatClient") ChatClient citizenChatClient,
                                 @Qualifier("officerChatClient") ChatClient officerChatClient,
                                 MinwonPromptTemplates promptTemplates,
                                 EgovMinwonProperties properties) {
        this.citizenChatClient = citizenChatClient;
        this.officerChatClient = officerChatClient;
        this.promptTemplates = promptTemplates;
        this.properties = properties;
    }

    @Override
    public String reply(MinwonPersona persona, String question, String channel, String category) {
        // 1) 입력 검증: 모델에 빈 프롬프트를 전달하면 제공사마다 다른 에러를 던진다.
        //    여기서 IllegalArgumentException으로 통일.
        if (!StringUtils.hasText(question)) {
            throw new IllegalArgumentException("민원 질문이 비어 있습니다.");
        }
        if (persona == null) {
            persona = MinwonPersona.CITIZEN;
        }

        // 2) 시스템 메시지 렌더링.
        //    오늘 날짜는 매 호출 시점에 새로 받는다. LLM이 "오늘"을 일관되게
        //    이해하지 못하는 한국어 모델 한계를 시스템 메시지로 보강.
        String today = LocalDate.now().toString();
        String systemMessage = promptTemplates.renderSystem(
                persona,
                properties.getOrgName(),
                properties.getPhone(),
                today
        );

        // 3) 사용자 메시지 렌더링.
        //    채널, 카테고리는 시민이 직접 입력하지 않는다. 보통 상담 채널 게이트웨이가
        //    자동으로 채워 준다. 이 장은 컨트롤러 파라미터로 받는다.
        String resolvedChannel = StringUtils.hasText(channel) ? channel : properties.getDefaultChannel();
        String userMessage = promptTemplates.renderUser(question, resolvedChannel, category);

        // 4) 페르소나에 맞는 ChatClient 선택 후 1회 호출.
        ChatClient chatClient = (persona == MinwonPersona.OFFICER)
                ? officerChatClient
                : citizenChatClient;

        log.debug("LLM 호출 — persona={}, channel={}, category={}, question.len={}",
                  persona, resolvedChannel, category, question.length());

        String answer = chatClient.prompt()
                .system(systemMessage)
                .user(userMessage)
                .call()
                .content();

        log.debug("LLM 응답 수신 — answer.len={}", answer == null ? 0 : answer.length());
        return answer;
    }
}
