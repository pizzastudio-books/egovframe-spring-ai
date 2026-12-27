package egovframework.springai.minwon.service;

import egovframework.springai.minwon.config.EgovMinwonProperties;
import egovframework.springai.minwon.prompt.MinwonPersona;
import egovframework.springai.minwon.prompt.MinwonPromptTemplates;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.UUID;

/**
 * {@link EgovMinwonService}의 5장 구현체.
 *
 * <p>4장 대비 변경:
 * <ul>
 *   <li>시민 호출 시 {@code sessionId}를 받아 {@link ChatMemory#CONVERSATION_ID}로
 *       사용. ChatMemory가 이전 대화를 자동 부착한다.</li>
 *   <li>sessionId가 null이면 UUID로 새 세션 생성 — 무세션 시민 호출도 지원.</li>
 *   <li>민원관 호출은 메모리를 쓰지 않으므로 sessionId 무시.</li>
 * </ul>
 *
 * <p>다음 챕터에서 추가될 책임:
 * <ul>
 *   <li>6장: RAG 컨텍스트 검색 후 사용자 메시지에 부착</li>
 *   <li>7장: 출처 인용 의무화</li>
 * </ul>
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
    public String reply(MinwonPersona persona,
                        String sessionId,
                        String question,
                        String channel,
                        String category) {
        if (!StringUtils.hasText(question)) {
            throw new IllegalArgumentException("민원 질문이 비어 있습니다.");
        }
        if (persona == null) {
            persona = MinwonPersona.CITIZEN;
        }

        String today = LocalDate.now().toString();
        String systemMessage = promptTemplates.renderSystem(
                persona,
                properties.getOrgName(),
                properties.getPhone(),
                today
        );

        String resolvedChannel = StringUtils.hasText(channel) ? channel : properties.getDefaultChannel();
        String userMessage = promptTemplates.renderUser(question, resolvedChannel, category);

        ChatClient chatClient = (persona == MinwonPersona.OFFICER)
                ? officerChatClient
                : citizenChatClient;

        // 시민 페르소나일 때만 sessionId를 사용한다. 민원관은 메모리가 없으므로 무시.
        // sessionId가 null이면 매 호출이 새 세션이 된다.
        String resolvedSessionId = (persona == MinwonPersona.CITIZEN)
                ? (StringUtils.hasText(sessionId) ? sessionId : UUID.randomUUID().toString())
                : null;

        log.debug("LLM 호출 — persona={}, sessionId={}, channel={}, category={}",
                  persona, resolvedSessionId, resolvedChannel, category);

        ChatClient.ChatClientRequestSpec spec = chatClient.prompt()
                .system(systemMessage)
                .user(userMessage);

        if (resolvedSessionId != null) {
            // ChatMemory.CONVERSATION_ID 키로 sessionId를 advisor 파라미터에 주입.
            // MessageChatMemoryAdvisor가 이 키를 통해 이전 대화를 로드한다.
            final String sid = resolvedSessionId;
            spec = spec.advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sid));
        }

        return spec.call().content();
    }
}
