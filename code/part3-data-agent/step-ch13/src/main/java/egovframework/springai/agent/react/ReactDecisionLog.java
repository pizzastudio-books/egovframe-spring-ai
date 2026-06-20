package egovframework.springai.agent.react;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ReAct 요청 단위 의사결정 로그.
 *
 * <p>키는 correlationId, 값은 요청 동안 누적된 {@link ReactStepRecord} 리스트다.
 * HTTP 요청 시작 시 {@link #start(String)}을 호출하고, 종료 시 {@link #finishAndDrain(String)}로
 * 회수하여 응답에 포함시킨다.
 *
 * <p>ConcurrentHashMap을 쓰는 이유는 운영 환경에서 한 인스턴스가 여러 요청을 동시
 * 처리하기 때문이다. ThreadLocal로도 충분하지만, Spring AI의 내부 도구 호출이
 * 별도 스레드에서 일어날 가능성에 대비해 명시적 키 기반 저장을 쓴다.
 *
 * <p>본 클래스는 일종의 단기 in-memory 저장소다. 영구 저장은 10장의 AuditLogStore가
 * 이미 담당하므로 본 클래스는 응답에 직접 노출할 한 묶음의 트레이스만 보관한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Component
public class ReactDecisionLog {

    private final Map<String, List<ReactStepRecord>> byCorrelation = new ConcurrentHashMap<>();

    /** 새 요청 시작. */
    public void start(String correlationId) {
        byCorrelation.put(correlationId, Collections.synchronizedList(new ArrayList<>()));
    }

    /** 1스텝 추가. 호출 순번은 본 메서드가 자동으로 매긴다. */
    public ReactStepRecord append(String correlationId, String toolName,
                                  String arguments, String observation,
                                  boolean success, long latencyMs) {
        List<ReactStepRecord> list = byCorrelation.computeIfAbsent(
                correlationId, k -> Collections.synchronizedList(new ArrayList<>()));
        int next = list.size() + 1;
        ReactStepRecord record = new ReactStepRecord(
                next, toolName, arguments, observation, success, latencyMs,
                java.time.LocalDateTime.now());
        list.add(record);
        return record;
    }

    /** 현재 누적 스텝 수. */
    public int currentStepCount(String correlationId) {
        List<ReactStepRecord> list = byCorrelation.get(correlationId);
        return list == null ? 0 : list.size();
    }

    /** 같은 toolName + arguments가 N회 연속 호출됐는지 확인. */
    public boolean isRepeatedAtTail(String correlationId, String toolName,
                                    String arguments, int threshold) {
        List<ReactStepRecord> list = byCorrelation.get(correlationId);
        if (list == null || list.size() < threshold) return false;
        int n = list.size();
        synchronized (list) {
            for (int i = n - threshold; i < n; i++) {
                ReactStepRecord r = list.get(i);
                if (!toolName.equals(r.toolName())) return false;
                if (!arguments.equals(r.arguments())) return false;
            }
        }
        return true;
    }

    /** 요청 종료 — 누적된 트레이스를 회수하고 메모리에서 제거. */
    public List<ReactStepRecord> finishAndDrain(String correlationId) {
        List<ReactStepRecord> list = byCorrelation.remove(correlationId);
        return list == null ? List.of() : List.copyOf(list);
    }
}
