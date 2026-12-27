package egovframework.springai.minwon.config;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 5장 ChatMemory 빈 등록.
 *
 * <p>이 클래스는 Spring AI 1.0.x의 {@link MessageWindowChatMemory}와 Redis
 * {@link ChatMemoryRepository}를 연결한다. 기본 윈도우 크기는 20개 메시지로 둔다.
 * 시민 상담 시나리오에서 이전 4~5턴(질문, 응답 쌍)이 유지되면 충분하다.
 *
 * <p>Spring AI 1.0.x는 chat-memory 저장소 스타터로 JDBC, Cassandra, Neo4j만 공식
 * 제공하고 Redis용 스타터는 제공하지 않는다. 그래서 이 책은 {@link ChatMemoryRepository}를
 * 직접 구현한 {@link RedisChatMemoryRepository}({@code spring-boot-starter-data-redis}
 * 기반)를 사용한다. Redis 연결 정보는 {@code application-*.yml}의 {@code spring.data.redis.*}를
 * 따른다.
 *
 * <p>Redis가 기동 중이 아니면 첫 호출에서 연결 오류가 난다. 망분리 환경의 단위 시연에서는
 * Redis 컨테이너(또는 임베디드 Redis)를 띄워 두는 것이 일반적이다. 이 장의
 * {@code docker-compose.yml}에 Redis Stack 7+ 컨테이너가 함께 포함된다.
 *
 * <p>대안:
 * <ul>
 *   <li>{@code InMemoryChatMemoryRepository}: 메모리 내. 테스트, POC용.</li>
 *   <li>JDBC 저장소({@code spring-ai-starter-model-chat-memory-repository-jdbc}): 관계형 DB 백엔드. 토큰 비용 감사가 함께 필요한 환경.</li>
 *   <li>Redis (이 장 채택): 직접 구현. 만료 정책, 다중 노드 친화적.</li>
 * </ul>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Configuration
public class EgovChatMemoryConfig {

    /**
     * 시민 ChatClient가 사용할 ChatMemory 빈.
     *
     * <p>직접 구현한 {@link RedisChatMemoryRepository}를 받아
     * {@link MessageWindowChatMemory}로 감싼다. 윈도우 크기는 20개로 둔다.
     * 1턴 평균 2메시지(user + assistant)이므로 약 10턴 대화를 유지한다.
     */
    @Bean
    public ChatMemory chatMemory(ChatMemoryRepository chatMemoryRepository) {
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(chatMemoryRepository)
                .maxMessages(20)
                .build();
    }
}
