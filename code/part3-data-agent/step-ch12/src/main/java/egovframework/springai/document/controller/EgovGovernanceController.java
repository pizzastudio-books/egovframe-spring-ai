package egovframework.springai.document.controller;

import egovframework.springai.document.governance.AuditLogEntry;
import egovframework.springai.document.governance.AuditLogStore;
import egovframework.springai.document.governance.CostTracker;
import egovframework.springai.document.governance.EvaluationReport;
import egovframework.springai.document.governance.EvaluationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 10장 거버넌스 운영 콘솔용 컨트롤러.
 *
 * <p>엔드포인트:
 * <ul>
 *   <li>{@code GET /api/v2/governance/audit-logs/recent?limit=N} — 최근 감사 로그</li>
 *   <li>{@code GET /api/v2/governance/audit-logs/{correlationId}} — 특정 요청의 감사 트레일</li>
 *   <li>{@code GET /api/v2/governance/cost/today} — 오늘 토큰 비용 누적</li>
 *   <li>{@code POST /api/v2/governance/evaluation/run?resource=...} — 정답셋 평가 실행</li>
 * </ul>
 *
 * <p>본 컨트롤러는 인증/권한이 빠져 있다. 실제 운영에서는 eGovFrame 권한관리
 * 또는 Spring Security로 "감사·운영자" 역할에만 접근을 허용해야 한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@RestController
@RequestMapping("/api/v2/governance")
@RequiredArgsConstructor
public class EgovGovernanceController {

    private final AuditLogStore auditLogStore;
    private final CostTracker costTracker;
    private final EvaluationService evaluationService;
    private final ResourceLoader resourceLoader;

    @GetMapping("/audit-logs/recent")
    public ResponseEntity<Map<String, Object>> recent(@RequestParam(defaultValue = "50") int limit) {
        List<AuditLogEntry> entries = auditLogStore.recent(limit);
        return ResponseEntity.ok(Map.of(
                "size", entries.size(),
                "entries", entries
        ));
    }

    @GetMapping("/audit-logs/{correlationId}")
    public ResponseEntity<Map<String, Object>> byCorrelation(@PathVariable String correlationId) {
        List<AuditLogEntry> entries = auditLogStore.findByCorrelationId(correlationId);
        if (entries.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    "status", "NOT_FOUND",
                    "correlationId", correlationId
            ));
        }
        return ResponseEntity.ok(Map.of(
                "correlationId", correlationId,
                "size", entries.size(),
                "entries", entries
        ));
    }

    @GetMapping("/cost/today")
    public ResponseEntity<Map<String, Map<String, Object>>> costToday() {
        return ResponseEntity.ok(costTracker.todaySummary());
    }

    /**
     * 정답셋 JSON 파일 경로를 받아 평가를 실행한다.
     *
     * <p>예: {@code POST /api/v2/governance/evaluation/run?resource=classpath:data/ground-truth/2026-05-week1.json}
     */
    @PostMapping("/evaluation/run")
    public ResponseEntity<?> runEvaluation(@RequestParam String resource) {
        try {
            Resource res = resourceLoader.getResource(resource);
            if (!res.exists()) {
                return ResponseEntity.badRequest().body(Map.of(
                        "status", "NOT_FOUND",
                        "resource", resource
                ));
            }
            EvaluationReport report = evaluationService.runFromResource(res);
            return ResponseEntity.ok(Map.of(
                    "totalCases", report.totalCases(),
                    "categoryAccuracy", String.format("%.3f", report.categoryAccuracy()),
                    "replyTypeAccuracy", String.format("%.3f", report.replyTypeAccuracy()),
                    "mismatches", report.mismatches(),
                    "executedAt", report.executedAt()
            ));
        } catch (IOException e) {
            log.warn("평가 실행 IO 오류 — resource={}, error={}", resource, e.getMessage());
            return ResponseEntity.internalServerError().body(Map.of(
                    "status", "IO_ERROR",
                    "resource", resource,
                    "message", e.getMessage()
            ));
        }
    }
}
