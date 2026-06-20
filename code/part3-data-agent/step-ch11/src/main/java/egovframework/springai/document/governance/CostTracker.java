package egovframework.springai.document.governance;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Map;

/**
 * 일자별·모델별 토큰 비용 누적 트래커.
 *
 * <p>Redis Hash 구조: 키 {@code egov:cost:{yyyy-MM-dd}}, 필드는 모델 이름,
 * 값은 {@code "{prompt}/{completion}/{calls}"} 형식의 문자열.
 * 단순 누적이 목적이라 자료구조를 단순하게 유지.
 *
 * <p>월별/연간 통계는 키 패턴 스캔으로 외부 도구가 집계한다. 본 챕터는 일자별
 * 카운트와 가상 단가 매핑까지만 제공.
 *
 * <p><strong>비용 단가 표</strong>는 외부 매핑 테이블에서 관리하는 편이 안전하다.
 * 본 클래스는 학습용 가상 단가를 둔다. 실제 운영에서는 다음 정책을 권장:
 * <ul>
 *   <li>application.yml의 {@code egov.cost.unit-prices.<model>} 키로 분리</li>
 *   <li>매월 운영자가 모델 가격표 변경 반영</li>
 *   <li>비용 임계 초과 시 알람 (Prometheus + Alertmanager)</li>
 * </ul>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Component
public class CostTracker {

    private static final String KEY_PREFIX = "egov:cost:";

    /** 학습용 가상 단가 — USD 기준 1,000 토큰당. 실제 운영시 외부 설정으로. */
    private static final Map<String, double[]> UNIT_PRICE_USD_PER_1K = Map.of(
            "gpt-4o-mini",  new double[]{0.00015, 0.00060},   // prompt, completion
            "gpt-4o",       new double[]{0.00250, 0.01000},
            "qwen3:4b",     new double[]{0.00000, 0.00000}    // 온프레미스 — 외부 비용 없음
    );

    private final StringRedisTemplate redis;

    public CostTracker(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * 한 번의 LLM 호출 비용을 누적한다.
     *
     * <p>본 메서드는 {@link AuditLogStore#save(AuditLogEntry)}와 함께 호출되는
     * 것이 자연스럽다 — 감사 로그가 한 줄 쌓일 때 비용도 한 줄 누적.
     */
    public void record(String model, long promptTokens, long completionTokens) {
        String dateKey = KEY_PREFIX + LocalDate.now();
        String field = model == null ? "unknown" : model;

        // 현재 값을 GET → 파싱 → 증분 → SET.
        // 동시성 보호를 위해 정확한 방법은 Lua 스크립트인데, 본 챕터 범위에서는
        // 단순 패턴이 보여주는 학습 효과를 우선한다. 운영 도입 시 Lua로 교체.
        String current = (String) redis.opsForHash().get(dateKey, field);
        long[] counts = parse(current);
        counts[0] += promptTokens;
        counts[1] += completionTokens;
        counts[2] += 1;
        redis.opsForHash().put(dateKey, field, counts[0] + "/" + counts[1] + "/" + counts[2]);
    }

    /**
     * 오늘 누적 비용을 모델별로 반환한다.
     *
     * @return 모델 → {@code Map}(promptTokens, completionTokens, calls, estimatedUsd)
     */
    public Map<String, Map<String, Object>> todaySummary() {
        return summary(LocalDate.now());
    }

    public Map<String, Map<String, Object>> summary(LocalDate date) {
        String dateKey = KEY_PREFIX + date;
        Map<Object, Object> entries = redis.opsForHash().entries(dateKey);
        java.util.Map<String, Map<String, Object>> result = new java.util.LinkedHashMap<>();
        for (Map.Entry<Object, Object> e : entries.entrySet()) {
            String model = String.valueOf(e.getKey());
            long[] counts = parse(String.valueOf(e.getValue()));
            double estimated = estimateUsd(model, counts[0], counts[1]);
            result.put(model, Map.of(
                    "promptTokens", counts[0],
                    "completionTokens", counts[1],
                    "calls", counts[2],
                    "estimatedUsd", round(estimated)
            ));
        }
        return result;
    }

    private static long[] parse(String raw) {
        long[] counts = new long[]{0, 0, 0};
        if (raw == null || raw.isBlank()) return counts;
        String[] parts = raw.split("/");
        for (int i = 0; i < Math.min(parts.length, 3); i++) {
            try {
                counts[i] = Long.parseLong(parts[i]);
            } catch (NumberFormatException ignored) {
                // 유실 데이터는 0으로 둠.
            }
        }
        return counts;
    }

    private static double estimateUsd(String model, long promptTokens, long completionTokens) {
        double[] price = UNIT_PRICE_USD_PER_1K.get(model);
        if (price == null) return 0.0;
        return price[0] * promptTokens / 1000.0 + price[1] * completionTokens / 1000.0;
    }

    private static double round(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
