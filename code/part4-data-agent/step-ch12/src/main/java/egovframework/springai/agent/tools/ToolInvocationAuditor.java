package egovframework.springai.agent.tools;

import egovframework.springai.agent.auth.EgovUserContextHolder;
import egovframework.springai.agent.react.ReactDecisionLog;
import egovframework.springai.agent.react.ReactLoopAbortException;
import egovframework.springai.agent.react.ReactProperties;
import egovframework.springai.document.governance.AuditLogEntry;
import egovframework.springai.document.governance.AuditLogStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * 도구 호출 1건을 감사·ReAct 트레이스에 동시에 기록하는 헬퍼.
 *
 * <p>11장 대비 변경:
 * <ol>
 *   <li>호출 시 {@code arguments} 문자열을 받는다 — ReactDecisionLog 구분에 사용.</li>
 *   <li>호출 직전 {@link #enforceLoopGuard} 호출 — 최대 스텝/반복 호출 방어.</li>
 *   <li>성공 시 {@link ReactDecisionLog#append}로 트레이스 한 줄 적재.</li>
 * </ol>
 *
 * <p>도구 메서드 코드의 변경은 호출부 한 줄뿐이다:
 * <pre>
 *   auditor.audit("getBudgetSummary", "BUDGET_READ",
 *                 "departmentCode=" + departmentCode,  // ← 추가된 인자
 *                 () -> ...);
 * </pre>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ToolInvocationAuditor {

    private final AuditLogStore auditLogStore;
    private final EgovUserContextHolder userContext;
    private final ReactDecisionLog decisionLog;
    private final ReactProperties reactProperties;

    /**
     * 도구 호출을 감사 로그 + ReAct 트레이스에 기록한다.
     *
     * @param toolName        @Tool 메서드 이름
     * @param permissionLabel 필요 권한 라벨 — 감사 로그 메타에 보존
     * @param arguments       매개변수 요약 — 트레이스 표시 및 루프 검출 키
     * @param action          실제 도구 실행 람다(권한 체크 포함)
     */
    public <T> T audit(String toolName, String permissionLabel, String arguments,
                       Supplier<T> action) {
        long t0 = System.currentTimeMillis();
        String correlationId = MDC.get("correlationId");
        if (correlationId == null) correlationId = UUID.randomUUID().toString();

        // 1) 루프/스텝 가드 — LLM에 던질 예외는 한국어로
        enforceLoopGuard(correlationId, toolName, arguments);

        T result = null;
        String error = null;
        boolean success = true;
        try {
            result = action.get();
            return result;
        } catch (RuntimeException e) {
            success = false;
            error = e.getClass().getSimpleName() + ": "
                    + (e.getMessage() == null ? "" : e.getMessage());
            throw e;
        } finally {
            long latency = System.currentTimeMillis() - t0;

            // 2) ReAct 트레이스에 1줄 추가 (성공/실패 무관)
            String observation = success
                    ? truncate(String.valueOf(result), 300)
                    : truncate("error: " + error, 300);
            decisionLog.append(correlationId, toolName, arguments, observation,
                    success, latency);

            // 3) 영구 감사 로그
            Map<String, String> meta = new HashMap<>();
            meta.put("toolName", toolName);
            meta.put("permission", permissionLabel);
            meta.put("arguments", truncate(arguments, 200));
            if (error != null) meta.put("error", truncate(error, 200));

            auditLogStore.save(new AuditLogEntry(
                    correlationId,
                    LocalDateTime.now(),
                    userContext.currentUserId(),
                    "n/a",
                    "tool:" + toolName,
                    "(tool-call)",
                    success ? truncate(String.valueOf(result), 500) : "(error)",
                    "tool:" + toolName,
                    0.0,
                    0L, 0L, latency,
                    List.of(),
                    meta
            ));
        }
    }

    private void enforceLoopGuard(String correlationId, String toolName, String arguments) {
        int current = decisionLog.currentStepCount(correlationId);
        if (current >= reactProperties.getMaxSteps()) {
            throw new ReactLoopAbortException(
                    "최대 스텝 수(" + reactProperties.getMaxSteps()
                            + ")를 초과했습니다. 더 이상 도구를 호출할 수 없습니다.");
        }
        if (decisionLog.isRepeatedAtTail(correlationId, toolName, arguments,
                reactProperties.getMaxRepeatedCalls())) {
            throw new ReactLoopAbortException(
                    "같은 도구 호출이 반복되어 루프로 판정되었습니다. tool="
                            + toolName + ", arguments=" + arguments);
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return "(null)";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
