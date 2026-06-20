package egovframework.springai.document.batch;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Redis List 기반 DLQ 저장소.
 *
 * <p>저장 구조:
 * <ul>
 *   <li>키: {@code egov:doc:dlq:{jobId}}</li>
 *   <li>값: {@link DeadLetterEntry} 한 건이 JSON으로 직렬화되어 LPUSH로 적재</li>
 *   <li>조회: LRANGE 0 -1 (전체) 또는 LRANGE 0 N (최근 N건)</li>
 *   <li>TTL: 7일 — 운영자가 분석 실패 패턴을 살펴볼 충분한 기간</li>
 * </ul>
 *
 * <p>Redis List를 고른 이유:
 * <ol>
 *   <li>적재(LPUSH)와 조회(LRANGE)가 O(1) ~ O(n).</li>
 *   <li>재처리 시 RPOP/LPOP으로 큐 의미론을 그대로 활용 가능.</li>
 *   <li>본격 메시지 브로커(RabbitMQ·Kafka)보다 운영 부담이 가볍다.</li>
 * </ol>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Component
public class DeadLetterStore {

    private static final String KEY_PREFIX = "egov:doc:dlq:";
    private static final Duration DLQ_TTL = Duration.ofDays(7);

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;

    public DeadLetterStore(StringRedisTemplate redis) {
        this.redis = redis;
        // record + LocalDateTime을 안전하게 직렬화하려면 JavaTimeModule 등록 필수.
        // 컨트롤러 응답에 쓰는 Spring Boot의 ObjectMapper와 별도 인스턴스를 만든 이유는
        // DLQ 직렬화는 Redis 영구 저장이라 외부 ObjectMapper 설정 변경에 영향받으면
        // 운영 시 호환성 문제가 생기기 때문이다.
        this.mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    }

    /** 실패 엔트리를 DLQ에 적재한다. */
    public void enqueue(String jobId, DeadLetterEntry entry) {
        try {
            String json = mapper.writeValueAsString(entry);
            String key = key(jobId);
            redis.opsForList().leftPush(key, json);
            redis.expire(key, DLQ_TTL);
            log.warn("DLQ 적재 — jobId={}, documentId={}, reason={}",
                     jobId, entry.documentId(), entry.reason());
        } catch (JsonProcessingException e) {
            log.error("DLQ 직렬화 실패 — documentId={}", entry.documentId(), e);
        }
    }

    /**
     * 최근 적재된 엔트리부터 조회한다.
     *
     * @param jobId 배치 작업 ID
     * @param limit 최대 반환 건수 — 0 이하이면 전체
     */
    public List<DeadLetterEntry> recent(String jobId, int limit) {
        long end = limit > 0 ? limit - 1 : -1L;
        List<String> raw = redis.opsForList().range(key(jobId), 0, end);
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<DeadLetterEntry> entries = new ArrayList<>(raw.size());
        for (String json : raw) {
            try {
                entries.add(mapper.readValue(json, DeadLetterEntry.class));
            } catch (JsonProcessingException e) {
                log.warn("DLQ 역직렬화 실패 — raw='{}'", json);
            }
        }
        return entries;
    }

    /** 현재 DLQ 적재 건수. */
    public long size(String jobId) {
        Long size = redis.opsForList().size(key(jobId));
        return size == null ? 0L : size;
    }

    private static String key(String jobId) {
        return KEY_PREFIX + jobId;
    }
}
