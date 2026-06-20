package egovframework.springai.document.governance;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 임베딩 유사도 기반 Semantic Cache의 Redis 구현.
 *
 * <p>구조:
 * <ul>
 *   <li>{@code egov:semcache:{namespace}:index} — Redis Set. 캐시 엔트리 ID 목록.</li>
 *   <li>{@code egov:semcache:{namespace}:vec:{id}} — String. 임베딩 벡터 JSON.</li>
 *   <li>{@code egov:semcache:{namespace}:resp:{id}} — String. 응답 텍스트.</li>
 *   <li>{@code egov:semcache:{namespace}:query:{id}} — String. 원본 질의(디버그·재현용).</li>
 * </ul>
 *
 * <p>조회 흐름:
 * <ol>
 *   <li>질의를 임베딩 모델로 벡터화.</li>
 *   <li>네임스페이스의 모든 캐시 엔트리를 순회하며 cosine similarity 계산.</li>
 *   <li>임계값 이상이면 응답 반환, 아니면 empty.</li>
 * </ol>
 *
 * <p><strong>주의 — 운영 규모</strong>: 본 구현은 캐시 엔트리 N에 대해 매 호출
 * O(N) 비교를 수행한다. N=100 이내는 합리적이지만, 그 이상이면 Redis Stack의
 * RediSearch VECTOR 인덱스(또는 Spring AI {@code RedisVectorStore})로 이전할 것.
 * 본 챕터는 학습 목적의 단순 구현이다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Component
public class RedisSemanticCache implements SemanticCache {

    private static final String PREFIX = "egov:semcache:";
    private static final Duration CACHE_TTL = Duration.ofDays(7);
    /** 최근 N개만 유사도 비교. 본 챕터의 단순 구현 한계. */
    private static final int MAX_ENTRIES_PER_LOOKUP = 100;

    private final EmbeddingModel embeddingModel;
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper = new ObjectMapper();

    /** 본 챕터 기본 임계값. 0.93 — 같은 의미를 잡으면서 다른 의미를 차단. */
    private final double similarityThreshold;

    public RedisSemanticCache(EmbeddingModel embeddingModel,
                              StringRedisTemplate redis,
                              @Value("${egov.semantic-cache.threshold:0.93}") double similarityThreshold) {
        this.embeddingModel = embeddingModel;
        this.redis = redis;
        this.similarityThreshold = similarityThreshold;
    }

    @Override
    public Optional<String> lookup(String namespace, String query) {
        if (query == null || query.isBlank()) return Optional.empty();

        float[] queryVec = embeddingModel.embed(query);
        Set<String> ids = redis.opsForSet().members(indexKey(namespace));
        if (ids == null || ids.isEmpty()) return Optional.empty();

        // 최근 N개만 비교 — 운영 규모에서는 RediSearch로 이전.
        List<String> trimmed = ids.stream().limit(MAX_ENTRIES_PER_LOOKUP).toList();

        String bestId = null;
        double bestSim = -1.0;
        for (String id : trimmed) {
            float[] vec = loadVector(namespace, id);
            if (vec == null || vec.length != queryVec.length) continue;
            double sim = cosine(queryVec, vec);
            if (sim > bestSim) {
                bestSim = sim;
                bestId = id;
            }
        }

        if (bestId != null && bestSim >= similarityThreshold) {
            String resp = redis.opsForValue().get(respKey(namespace, bestId));
            if (resp != null) {
                log.info("시맨틱 캐시 적중 — namespace={}, similarity={}", namespace,
                         String.format("%.3f", bestSim));
                return Optional.of(resp);
            }
        }
        log.debug("시맨틱 캐시 비적중 — namespace={}, bestSim={}", namespace, bestSim);
        return Optional.empty();
    }

    @Override
    public void store(String namespace, String query, String response) {
        if (query == null || response == null) return;

        float[] vec = embeddingModel.embed(query);
        String id = UUID.randomUUID().toString();

        try {
            redis.opsForValue().set(vecKey(namespace, id), mapper.writeValueAsString(vec), CACHE_TTL);
            redis.opsForValue().set(respKey(namespace, id), response, CACHE_TTL);
            redis.opsForValue().set(queryKey(namespace, id), query, CACHE_TTL);
            redis.opsForSet().add(indexKey(namespace), id);
            redis.expire(indexKey(namespace), CACHE_TTL);
        } catch (JsonProcessingException e) {
            log.warn("Semantic Cache 직렬화 실패 — id={}", id, e);
        }
    }

    private float[] loadVector(String namespace, String id) {
        String json = redis.opsForValue().get(vecKey(namespace, id));
        if (json == null) return null;
        try {
            return mapper.readValue(json, float[].class);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private static double cosine(float[] a, float[] b) {
        double dot = 0.0, na = 0.0, nb = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        if (na == 0.0 || nb == 0.0) return 0.0;
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    private static String indexKey(String namespace) {
        return PREFIX + namespace + ":index";
    }

    private static String vecKey(String namespace, String id) {
        return PREFIX + namespace + ":vec:" + id;
    }

    private static String respKey(String namespace, String id) {
        return PREFIX + namespace + ":resp:" + id;
    }

    private static String queryKey(String namespace, String id) {
        return PREFIX + namespace + ":query:" + id;
    }
}
