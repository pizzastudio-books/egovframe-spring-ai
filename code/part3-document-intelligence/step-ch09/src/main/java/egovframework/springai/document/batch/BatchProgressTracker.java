package egovframework.springai.document.batch;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;

/**
 * Redis Hash 기반 배치 진행 상태 트래커.
 *
 * <p>설계 의도:
 * <ul>
 *   <li>키: {@code egov:doc:batch:{jobId}}</li>
 *   <li>해시 필드: total / completed / failed / status / startedAt / finishedAt</li>
 *   <li>TTL: 24시간: 운영 콘솔이 늦게 확인해도 진행 상태가 살아 있다.</li>
 * </ul>
 *
 * <p>Redis Hash를 고른 이유:
 * <ol>
 *   <li>완료, 실패 카운터를 원자적으로 증분 가능({@code HINCRBY}).
 *       여러 워커 스레드가 동시에 갱신해도 경쟁 상태 없음.</li>
 *   <li>한 jobId 안의 모든 필드를 한 번의 조회({@code HGETALL})로 가져옴.</li>
 *   <li>TTL을 키 단위로 설정해 자연스럽게 만료.</li>
 * </ol>
 *
 * <p>이 클래스가 {@link StringRedisTemplate}을 쓰는 이유는 RedisTemplate&lt;Object,
 * Object&gt;의 직렬화 설정 부담을 피하려는 것이다. 모든 값을 문자열로 저장하고,
 * 컨버전은 이 클래스 안에서 명시적으로 한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BatchProgressTracker {

    /** Redis 키 prefix. 한 클러스터에 여러 서비스가 공존할 때 충돌 회피용. */
    private static final String KEY_PREFIX = "egov:doc:batch:";

    /** 배치 진행 상태 TTL. 24시간이면 운영 콘솔이 다음 날까지 진행 결과를 본다. */
    private static final Duration STATUS_TTL = Duration.ofHours(24);

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final StringRedisTemplate redis;

    /**
     * 새 배치 작업을 등록한다.
     *
     * @param total 총 처리 대상 수
     * @return 생성된 jobId
     */
    public String start(long total) {
        String jobId = UUID.randomUUID().toString();
        String key = key(jobId);
        HashOperations<String, Object, Object> hash = redis.opsForHash();
        hash.put(key, "total", String.valueOf(total));
        hash.put(key, "completed", "0");
        hash.put(key, "failed", "0");
        hash.put(key, "status", "RUNNING");
        hash.put(key, "startedAt", LocalDateTime.now().format(ISO));
        redis.expire(key, STATUS_TTL);
        log.info("배치 작업 등록 — jobId={}, total={}", jobId, total);
        return jobId;
    }

    /** 완료 카운터를 1 증분한다. */
    public void incrementCompleted(String jobId) {
        redis.opsForHash().increment(key(jobId), "completed", 1L);
    }

    /** 실패 카운터를 1 증분한다. */
    public void incrementFailed(String jobId) {
        redis.opsForHash().increment(key(jobId), "failed", 1L);
    }

    /** 배치 작업을 종료 상태로 마감한다. */
    public void finish(String jobId, String status) {
        String key = key(jobId);
        HashOperations<String, Object, Object> hash = redis.opsForHash();
        hash.put(key, "status", status);
        hash.put(key, "finishedAt", LocalDateTime.now().format(ISO));
        redis.expire(key, STATUS_TTL);
        log.info("배치 작업 종료 — jobId={}, status={}", jobId, status);
    }

    /** 현재 진행 상태 스냅숏을 반환한다. jobId가 없으면 null. */
    public BatchJobStatus snapshot(String jobId) {
        String key = key(jobId);
        Map<Object, Object> entries = redis.opsForHash().entries(key);
        if (entries.isEmpty()) {
            return null;
        }
        return new BatchJobStatus(
                jobId,
                parseLong(entries.get("total")),
                parseLong(entries.get("completed")),
                parseLong(entries.get("failed")),
                String.valueOf(entries.getOrDefault("status", "UNKNOWN")),
                parseDateTime(entries.get("startedAt")),
                parseDateTime(entries.get("finishedAt"))
        );
    }

    private static String key(String jobId) {
        return KEY_PREFIX + jobId;
    }

    private static long parseLong(Object v) {
        if (v == null) return 0L;
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static LocalDateTime parseDateTime(Object v) {
        if (v == null) return null;
        try {
            return LocalDateTime.parse(String.valueOf(v), ISO);
        } catch (Exception e) {
            return null;
        }
    }
}
