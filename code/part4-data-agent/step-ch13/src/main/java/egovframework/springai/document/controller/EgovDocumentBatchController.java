package egovframework.springai.document.controller;

import egovframework.springai.document.batch.BatchJobStatus;
import egovframework.springai.document.batch.BatchProgressTracker;
import egovframework.springai.document.batch.DeadLetterEntry;
import egovframework.springai.document.batch.DeadLetterStore;
import egovframework.springai.document.batch.DocumentBatchService;
import egovframework.springai.document.domain.OfficialDocument;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 9장: 대량 공문 야간 배치를 위한 컨트롤러.
 *
 * <p>엔드포인트:
 * <ul>
 *   <li>{@code POST /api/v2/documents/batch}: 배치 시작(즉시 jobId 반환)</li>
 *   <li>{@code GET  /api/v2/documents/batch/{jobId}}: 진행 상태 조회</li>
 *   <li>{@code GET  /api/v2/documents/batch/{jobId}/dead-letters}: 실패 격리 목록</li>
 * </ul>
 *
 * <p>운영 시나리오: 매일 새벽 1시 cron이 이 컨트롤러를 호출하여 야간 배치를 트리거하고,
 * 오전 9시 운영자가 진행 상태와 DLQ를 확인한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@RestController
@RequestMapping("/api/v2/documents/batch")
@RequiredArgsConstructor
@Validated
public class EgovDocumentBatchController {

    private final DocumentBatchService batchService;
    private final BatchProgressTracker progressTracker;
    private final DeadLetterStore deadLetterStore;

    /**
     * 배치 작업을 시작한다. 호출은 즉시 jobId를 반환하고, 실제 분석은 백그라운드 진행.
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> startBatch(
            @Valid @RequestBody BatchSubmitRequest request) {
        String jobId = batchService.submit(request.documents());
        log.info("배치 작업 시작 — jobId={}, total={}", jobId, request.documents().size());
        return ResponseEntity.accepted().body(Map.of(
                "jobId", jobId,
                "total", request.documents().size(),
                "statusUrl", "/api/v2/documents/batch/" + jobId
        ));
    }

    /**
     * 배치 진행 상태를 조회한다. 운영 콘솔이 5~10초 간격으로 호출하는 폴링 패턴.
     */
    @GetMapping("/{jobId}")
    public ResponseEntity<?> getStatus(@PathVariable String jobId) {
        BatchJobStatus status = progressTracker.snapshot(jobId);
        if (status == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    "status", "NOT_FOUND",
                    "jobId", jobId
            ));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("jobId", status.jobId());
        body.put("status", status.status());
        body.put("total", status.total());
        body.put("completed", status.completed());
        body.put("failed", status.failed());
        body.put("progress", status.progressLabel());
        body.put("startedAt", status.startedAt());
        body.put("finishedAt", status.finishedAt());   // 진행 중에는 null
        body.put("deadLetterCount", deadLetterStore.size(jobId));
        return ResponseEntity.ok(body);
    }

    /**
     * DLQ에 격리된 실패 공문 목록을 조회한다. 운영자가 사유별로 패턴을 분석한다.
     *
     * @param limit 최근 N건만 반환 (기본 50, 0이면 전체)
     */
    @GetMapping("/{jobId}/dead-letters")
    public ResponseEntity<Map<String, Object>> getDeadLetters(
            @PathVariable String jobId,
            @RequestParam(defaultValue = "50") int limit) {
        List<DeadLetterEntry> entries = deadLetterStore.recent(jobId, limit);
        return ResponseEntity.ok(Map.of(
                "jobId", jobId,
                "size", entries.size(),
                "totalSize", deadLetterStore.size(jobId),
                "entries", entries
        ));
    }

    /** 배치 요청 본문. */
    public record BatchSubmitRequest(
            @NotEmpty @Size(max = 10_000) List<@NotNull @Valid OfficialDocument> documents
    ) {
    }
}
