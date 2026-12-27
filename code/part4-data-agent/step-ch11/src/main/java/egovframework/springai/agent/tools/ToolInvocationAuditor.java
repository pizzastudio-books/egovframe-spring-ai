package egovframework.springai.agent.tools;

import egovframework.springai.agent.auth.EgovUserContextHolder;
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
 * 도구 호출 1건을 감사 로그에 기록하는 헬퍼.
 *
 * <p>호출 패턴:
 * <pre>
 *   return auditor.audit("getBudgetSummary", "BUDGET_READ", () -> {
 *       userContext.requirePermission("getBudgetSummary", BUDGET_READ);
 *       return doFetchBudget(...);
 *   });
 * </pre>
 *
 * <p>이 클래스는 10장의 {@link AuditLogStore}를 재사용해 LLM 호출과 도구 호출이
 * 같은 감사 트레일로 묶이도록 한다. correlationId가 같으면 운영 콘솔에서 한 화면에
 * 모인다.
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

    /**
     * 권한 확인은 호출자가 직접 한다(LLM 메시지를 더 정확히 만들기 위해).
     * 이 메서드는 도구 실행 자체의 성공/실패 + 감사 로그만 책임진다.
     */
    public <T> T audit(String toolName, String permissionLabel, Supplier<T> action) {
        long t0 = System.currentTimeMillis();
        String correlationId = MDC.get("correlationId");
        if (correlationId == null) correlationId = UUID.randomUUID().toString();

        T result = null;
        String error = null;
        try {
            result = action.get();
            return result;
        } catch (RuntimeException e) {
            error = e.getClass().getSimpleName() + ": "
                    + (e.getMessage() == null ? "" : e.getMessage());
            throw e;
        } finally {
            long latency = System.currentTimeMillis() - t0;
            Map<String, String> meta = new HashMap<>();
            meta.put("toolName", toolName);
            meta.put("permission", permissionLabel);
            if (error != null) meta.put("error", truncate(error, 200));

            String resp = result == null ? "(no-result)" : truncate(String.valueOf(result), 500);

            auditLogStore.save(new AuditLogEntry(
                    correlationId,
                    LocalDateTime.now(),
                    userContext.currentUserId(),
                    "n/a",
                    "tool:" + toolName,
                    "(tool-call)",
                    resp,
                    "tool:" + toolName,
                    0.0,
                    0L, 0L, latency,
                    List.of(),
                    meta
            ));
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
