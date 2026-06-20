package egovframework.springai.document.batch;

import egovframework.springai.document.domain.DocumentAnalysis;
import egovframework.springai.document.domain.OfficialDocument;
import egovframework.springai.document.service.DocumentAnalysisException;
import egovframework.springai.document.service.EgovDocumentAnalysisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * {@link DocumentBatchService}의 9장 기본 구현체.
 *
 * <p>핵심 흐름:
 * <ol>
 *   <li>호출 즉시 {@link BatchProgressTracker#start(long)}로 jobId 생성.</li>
 *   <li>{@code AsyncTaskExecutor}에 단일 Runnable 제출.</li>
 *   <li>해당 Runnable이 공문 목록을 순회하며 분석 실행, 결과/실패를 Tracker와 DLQ에 누적.</li>
 *   <li>전체 완료 시 {@link BatchProgressTracker#finish(String, String)}로 마감.</li>
 * </ol>
 *
 * <p>중요 결정 사항:
 * <ul>
 *   <li><strong>순차 처리</strong>를 선택한 이유: LLM 호출은 외부 API 레이트 리밋이
 *       흔하다. 동시 요청을 늘리면 429 에러가 폭증한다. 운영 환경에 따라 N-way
 *       동시 처리로 확장하되, 본 챕터는 기본 안전값으로 시작한다.</li>
 *   <li><strong>전체 try/catch</strong>: 한 건의 분석 실패가 배치 전체를 중단시키지
 *       않도록 각 건마다 격리. DLQ에 적재 후 다음 건으로 진행.</li>
 *   <li><strong>예외 분류</strong>: {@link DocumentAnalysisException}만 DLQ로 보낸다.
 *       그 외(IllegalArgumentException 등 입력 자체 오류)는 입력 단계의 사전 검증
 *       대상이라 격리하지 않고 로그만 남긴다.</li>
 * </ul>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentBatchServiceImpl implements DocumentBatchService {

    private final EgovDocumentAnalysisService analysisService;
    private final BatchProgressTracker progressTracker;
    private final DeadLetterStore deadLetterStore;

    @Qualifier("documentBatchExecutor")
    private final AsyncTaskExecutor executor;

    @Override
    public String submit(List<OfficialDocument> documents) {
        if (documents == null || documents.isEmpty()) {
            throw new IllegalArgumentException("배치 입력이 비어 있습니다.");
        }
        if (documents.size() > 10_000) {
            // 운영 안전선. 더 큰 배치는 외부 메시지 큐로 분할 권장.
            throw new IllegalArgumentException(
                    "한 배치는 최대 10,000건. 현재 " + documents.size() + "건");
        }

        final String jobId = progressTracker.start(documents.size());

        // 단일 Runnable로 제출 — 내부에서 순차 처리.
        executor.execute(() -> runJob(jobId, documents));

        return jobId;
    }

    /**
     * 백그라운드 스레드에서 실제 분석 루프를 수행한다.
     *
     * <p>본 메서드의 예외는 절대로 throw하지 않는다. 어떤 예외가 발생해도 배치 전체
     * 상태를 FAILED로 마감하고 정상 종료한다. AsyncTaskExecutor 안에서 던진 예외는
     * 디폴트 핸들러에서만 로깅되어 운영 추적이 어려워진다.
     */
    private void runJob(String jobId, List<OfficialDocument> documents) {
        log.info("배치 시작 — jobId={}, total={}", jobId, documents.size());
        try {
            for (OfficialDocument doc : documents) {
                processOne(jobId, doc);
            }
            progressTracker.finish(jobId, "COMPLETED");
            log.info("배치 완료 — jobId={}", jobId);
        } catch (Throwable t) {
            // for 루프 안에서 catch하지 못한 예상 못한 오류 (예: Tracker Redis 단절).
            log.error("배치 비정상 종료 — jobId={}", jobId, t);
            progressTracker.finish(jobId, "FAILED");
        }
    }

    private void processOne(String jobId, OfficialDocument doc) {
        try {
            DocumentAnalysis analysis = analysisService.analyze(doc);
            // 본 챕터는 분석 결과를 DB에 영구 저장하지 않는다 — 10장에서 감사 로그
            // 표준과 함께 본격 영속화를 다룬다. 본 챕터의 결과는 로그·메트릭에만 흐른다.
            log.debug("분석 OK — jobId={}, documentId={}, category={}",
                      jobId, doc.documentId(), analysis.category());
            progressTracker.incrementCompleted(jobId);
        } catch (DocumentAnalysisException e) {
            log.warn("분석 실패 — jobId={}, documentId={}, reason={}",
                     jobId, doc.documentId(), e.getMessage());
            deadLetterStore.enqueue(jobId, new DeadLetterEntry(
                    doc.documentId(),
                    truncate(e.getMessage(), 200),
                    1,
                    LocalDateTime.now()
            ));
            progressTracker.incrementFailed(jobId);
        } catch (Exception e) {
            // 비분석 예외 — 입력 검증 실패 등. DLQ로 보내지 않는다.
            log.error("배치 처리 중 비분석 예외 — jobId={}, documentId={}",
                      jobId, doc.documentId(), e);
            progressTracker.incrementFailed(jobId);
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return "(null)";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
