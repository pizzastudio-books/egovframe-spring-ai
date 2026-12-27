package egovframework.springai.minwon.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Redis 기반 {@link ChatMemoryRepository} 직접 구현.
 *
 * <p>Spring AI 1.0.x는 chat-memory 저장소 스타터로 JDBC, Cassandra, Neo4j만 공식 제공한다.
 * Redis용 스타터는 제공하지 않으므로, Redis에 대화 기억을 두려면 {@link ChatMemoryRepository}
 * 인터페이스(메서드 4개)를 직접 구현한다. 의존성은 {@code spring-boot-starter-data-redis}
 * 하나면 충분하다.
 *
 * <p>저장 구조는 다음과 같다.
 * <ul>
 *   <li>대화별 메시지: Redis List {@code minwon:chatmemory:{conversationId}} 에 순서대로 적재.
 *       각 원소는 {@code {"type":"USER","text":"..."}} 형태의 JSON 한 줄.</li>
 *   <li>대화 ID 집합: Redis Set {@code minwon:chatmemory:ids} 로 전체 대화 목록을 추적.</li>
 * </ul>
 *
 * <p>{@link Message}는 인터페이스라 그대로 직렬화하면 구현 타입 정보가 사라진다. 그래서
 * 메시지 종류({@code USER}/{@code ASSISTANT}/{@code SYSTEM})와 본문 텍스트만 저장하고,
 * 읽을 때 종류에 맞는 메시지 객체로 복원한다. 민원 상담의 윈도우 메모리에는 이 세 종류면
 * 충분하다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Repository
public class RedisChatMemoryRepository implements ChatMemoryRepository {

    private static final String KEY_PREFIX = "minwon:chatmemory:";
    private static final String IDS_KEY = "minwon:chatmemory:ids";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public RedisChatMemoryRepository(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    private String key(String conversationId) {
        return KEY_PREFIX + conversationId;
    }

    @Override
    public List<String> findConversationIds() {
        Set<String> ids = redis.opsForSet().members(IDS_KEY);
        return ids == null ? List.of() : new ArrayList<>(ids);
    }

    @Override
    public List<Message> findByConversationId(String conversationId) {
        List<String> rows = redis.opsForList().range(key(conversationId), 0, -1);
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<Message> messages = new ArrayList<>(rows.size());
        for (String row : rows) {
            messages.add(deserialize(row));
        }
        return messages;
    }

    /**
     * 대화 전체를 통째로 교체 저장한다. {@code MessageWindowChatMemory}가 윈도우 크기에 맞춰
     * 잘라낸 메시지 목록을 넘기므로, 기존 키를 지우고 새로 적재하는 방식이 가장 단순하고 안전하다.
     */
    @Override
    public void saveAll(String conversationId, List<Message> messages) {
        String key = key(conversationId);
        redis.delete(key);
        if (messages != null && !messages.isEmpty()) {
            List<String> rows = new ArrayList<>(messages.size());
            for (Message message : messages) {
                rows.add(serialize(message));
            }
            redis.opsForList().rightPushAll(key, rows);
        }
        redis.opsForSet().add(IDS_KEY, conversationId);
    }

    @Override
    public void deleteByConversationId(String conversationId) {
        redis.delete(key(conversationId));
        redis.opsForSet().remove(IDS_KEY, conversationId);
    }

    private String serialize(Message message) {
        try {
            StoredMessage stored = new StoredMessage(message.getMessageType().getValue(), message.getText());
            return objectMapper.writeValueAsString(stored);
        } catch (Exception e) {
            throw new IllegalStateException("메시지 직렬화 실패", e);
        }
    }

    private Message deserialize(String row) {
        try {
            StoredMessage stored = objectMapper.readValue(row, StoredMessage.class);
            return switch (stored.type()) {
                case "assistant" -> new AssistantMessage(stored.text());
                case "system" -> new SystemMessage(stored.text());
                // user 및 그 외(tool 등)는 사용자 측 입력으로 복원. 윈도우 메모리에서는 충분하다.
                default -> new UserMessage(stored.text());
            };
        } catch (Exception e) {
            throw new IllegalStateException("메시지 역직렬화 실패", e);
        }
    }

    /** Redis에 저장하는 최소 표현. 메시지 종류와 본문만 남긴다. */
    private record StoredMessage(String type, String text) {
    }
}
