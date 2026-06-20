package egovframework.springai.document.governance;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 감사 로그 영구 저장소.
 *
 * <p>본 구현은 다음 두 가지 인덱스를 동시에 관리한다.
 * <ol>
 *   <li><strong>전체 시계열 인덱스</strong> — Redis ZSET. score는 epochMillis.
 *       시간 범위 조회({@code ZRANGEBYSCORE})에 유리.</li>
 *   <li><strong>correlationId 인덱스</strong> — Redis Hash.
 *       한 HTTP 요청에서 발생한 모든 LLM 호출을 한 번에 묶어 조회.</li>
 * </ol>
 *
 * <p>본 챕터는 Redis로 충분한 운영 규모를 가정한다. 더 큰 규모에선
 * Elasticsearch·BigQuery·S3 등으로 이전한다. 본 인터페이스만 유지하면 호출자 코드는
 * 바뀌지 않는다.
 *
 * <p>저장 정책: 90일 TTL. 공공기관 정보공개 청구 시한(통상 10일)과 감사 주기를
 * 고려한 보수적 값. 보안 검토에 따라 1년·3년으로 확장 가능.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Component
public class AuditLogStore {

    /** 전체 시계열 인덱스 키. ZSET. */
    private static final String TIMELINE_KEY = "egov:audit:timeline";

    /** correlationId 인덱스 키 prefix. Hash. */
    private static final String CORRELATION_KEY_PREFIX = "egov:audit:by-correlation:";

    /** 엔트리 본문 키 prefix. String. */
    private static final String ENTRY_KEY_PREFIX = "egov:audit:entry:";

    /** 90일 보관. */
    private static final Duration TTL = Duration.ofDays(90);

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;

    public AuditLogStore(StringRedisTemplate redis) {
        this.redis = redis;
        this.mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    }

    /**
     * 감사 로그 1건을 저장한다.
     *
     * <p>3개의 Redis 키를 갱신한다 — 본문(STRING), 시계열 인덱스(ZSET),
     * correlation 인덱스(HASH). 트랜잭션을 묶지 않은 이유는 일부 실패해도
     * 운영 결과에 큰 영향이 없고, 트랜잭션 도입은 본 챕터 범위 밖이라서다.
     */
    public void save(AuditLogEntry entry) {
        try {
            String json = mapper.writeValueAsString(entry);
            String entryKey = ENTRY_KEY_PREFIX + entry.correlationId() + ":"
                    + entry.timestamp().toString();
            // 1) 본문 저장
            redis.opsForValue().set(entryKey, json, TTL);
            // 2) 시계열 인덱스 — score = epochMillis
            long epochMs = entry.timestamp()
                    .atZone(java.time.ZoneId.systemDefault())
                    .toInstant().toEpochMilli();
            redis.opsForZSet().add(TIMELINE_KEY, entryKey, epochMs);
            // 3) correlation 인덱스
            String corrKey = CORRELATION_KEY_PREFIX + entry.correlationId();
            redis.opsForList().rightPush(corrKey, entryKey);
            redis.expire(corrKey, TTL);
        } catch (JsonProcessingException e) {
            log.error("감사 로그 직렬화 실패 — correlationId={}", entry.correlationId(), e);
        }
    }

    /** correlationId에 묶인 모든 엔트리를 시간순으로 조회. */
    public List<AuditLogEntry> findByCorrelationId(String correlationId) {
        String corrKey = CORRELATION_KEY_PREFIX + correlationId;
        List<String> entryKeys = redis.opsForList().range(corrKey, 0, -1);
        if (entryKeys == null || entryKeys.isEmpty()) {
            return List.of();
        }
        return loadEntries(entryKeys);
    }

    /**
     * 최근 N건을 시간 역순으로 조회한다.
     *
     * <p>운영 콘솔의 "최근 감사 로그" 화면이 이 메서드를 호출.
     */
    public List<AuditLogEntry> recent(int limit) {
        Set<String> entryKeys = redis.opsForZSet()
                .reverseRange(TIMELINE_KEY, 0, Math.max(0, limit - 1));
        if (entryKeys == null || entryKeys.isEmpty()) {
            return List.of();
        }
        return loadEntries(new ArrayList<>(entryKeys));
    }

    private List<AuditLogEntry> loadEntries(List<String> entryKeys) {
        List<AuditLogEntry> result = new ArrayList<>(entryKeys.size());
        for (String entryKey : entryKeys) {
            String json = redis.opsForValue().get(entryKey);
            if (json == null) continue;
            try {
                result.add(mapper.readValue(json, AuditLogEntry.class));
            } catch (JsonProcessingException e) {
                log.warn("감사 로그 역직렬화 실패 — entryKey={}", entryKey);
            }
        }
        return result;
    }
}
