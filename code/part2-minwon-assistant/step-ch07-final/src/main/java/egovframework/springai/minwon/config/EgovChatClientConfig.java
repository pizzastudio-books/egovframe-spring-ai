package egovframework.springai.minwon.config;

import egovframework.springai.minwon.advisor.AuditLogAdvisor;
import egovframework.springai.minwon.advisor.PiiMaskAdvisor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 6장 ChatClient 빈 등록 설정.
 *
 * <p>5장 대비 변경: 시민 ChatClient에 {@link QuestionAnswerAdvisor}(RAG Advisor)가
 * 추가된다. VectorStore 검색 결과 상위 4개가 자동으로 시스템 메시지 아래에 부착된다.
 *
 * <p>5장과 동일하게 유지된 것:
 * <ul>
 *   <li>{@link PiiMaskAdvisor} + {@link AuditLogAdvisor}</li>
 *   <li>{@link MessageChatMemoryAdvisor}로 ChatMemory 자동 연결</li>
 * </ul>
 *
 * <p>Advisor 체인 순서 (시민 ChatClient):
 * <ol>
 *   <li>{@link PiiMaskAdvisor}: 첫 번째. 마스킹된 사용자 메시지로 RAG 검색을 한다.</li>
 *   <li>{@link AuditLogAdvisor}: 마스킹된 메시지, 응답, 토큰 기록.</li>
 *   <li>{@link MessageChatMemoryAdvisor}: 이전 대화 부착.</li>
 *   <li>{@link QuestionAnswerAdvisor}: VectorStore 검색 + 컨텍스트 주입.</li>
 * </ol>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Configuration
public class EgovChatClientConfig {

    /**
     * 시민 페르소나 전용 ChatClient.
     *
     * <p>5장에서 추가된 것:
     * <ul>
     *   <li>{@link PiiMaskAdvisor} + {@link AuditLogAdvisor} 부착</li>
     *   <li>{@link MessageChatMemoryAdvisor}로 ChatMemory 자동 연결</li>
     * </ul>
     *
     * <p>{@code MessageChatMemoryAdvisor.builder}는 ChatMemory 인스턴스를 받아
     * sessionId 기반의 대화 자동 부착을 활성화한다. sessionId는 호출 시점에
     * {@code .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, ...))}로 넘긴다.
     */
    @Bean
    @Qualifier("citizenChatClient")
    public ChatClient citizenChatClient(ChatClient.Builder builder,
                                        ChatMemory chatMemory,
                                        VectorStore vectorStore,
                                        PiiMaskAdvisor piiMaskAdvisor,
                                        AuditLogAdvisor auditLogAdvisor) {
        // 6장 신규: QuestionAnswerAdvisor: VectorStore에서 검색 결과를 자동으로
        // 시스템 메시지에 부착한다. topK=4, 유사도 ≥ 0.5만 채택.
        QuestionAnswerAdvisor ragAdvisor = QuestionAnswerAdvisor.builder(vectorStore)
                .searchRequest(SearchRequest.builder()
                        .topK(4)
                        .similarityThreshold(0.5)
                        .build())
                .build();

        return builder
                .defaultAdvisors(
                        piiMaskAdvisor,
                        auditLogAdvisor,
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        ragAdvisor
                )
                .build();
    }

    /**
     * 근거 인용 답변({@code /cited}) 전용 ChatClient.
     *
     * <p>{@code CitedAnswerService}에서 시행일 필터를 적용해 직접 검색하므로
     * {@link QuestionAnswerAdvisor}를 등록하지 않는다. 등록하면 필터를 거치지 않은
     * 청크가 프롬프트에 추가된다.
     */
    @Bean
    @Qualifier("citedChatClient")
    public ChatClient citedChatClient(ChatClient.Builder builder,
                                      ChatMemory chatMemory,
                                      PiiMaskAdvisor piiMaskAdvisor,
                                      AuditLogAdvisor auditLogAdvisor) {
        return builder
                .defaultAdvisors(
                        piiMaskAdvisor,
                        auditLogAdvisor,
                        MessageChatMemoryAdvisor.builder(chatMemory).build()
                )
                .build();
    }

    /**
     * 민원관 전용 ChatClient.
     *
     * <p>민원관은 통상 회신 초안 1회 호출에서 끝나므로 ChatMemory는 두지 않는다.
     * 다만 감사, PII 마스킹은 동일하게 적용한다. 운영 요구가 바뀌면 5장 이후에
     * ChatMemory를 붙이는 것이 자연스럽다.
     */
    @Bean
    @Qualifier("officerChatClient")
    public ChatClient officerChatClient(ChatClient.Builder builder,
                                        PiiMaskAdvisor piiMaskAdvisor,
                                        AuditLogAdvisor auditLogAdvisor) {
        return builder
                .defaultAdvisors(piiMaskAdvisor, auditLogAdvisor)
                .build();
    }

    /**
     * 분류 전용 ChatClient. 4장과 동일 옵션, Advisor 없음.
     *
     * <p>Advisor를 두지 않는 이유:
     * <ul>
     *   <li>분류는 세션 무관 단발성: 메모리 불필요</li>
     *   <li>분류 본문은 컨트롤러에서 입력 검증 + 마스킹 후 호출하는 게 자연스러움</li>
     *   <li>분류 응답은 JSON이므로 별도 감사 형식(컨트롤러에서 기록)</li>
     * </ul>
     */
    @Bean
    @Qualifier("classifierChatClient")
    public ChatClient classifierChatClient(ChatClient.Builder builder) {
        ChatOptions classifyOptions = ChatOptions.builder()
                .temperature(0.0)
                .build();

        return builder
                .defaultOptions(classifyOptions)
                .build();
    }

    /** Advisor 빈: 이 클래스의 시민, 민원관 ChatClient 빈에 주입된다. */
    @Bean
    public PiiMaskAdvisor piiMaskAdvisor() {
        return new PiiMaskAdvisor();
    }

    @Bean
    public AuditLogAdvisor auditLogAdvisor() {
        return new AuditLogAdvisor();
    }
}
