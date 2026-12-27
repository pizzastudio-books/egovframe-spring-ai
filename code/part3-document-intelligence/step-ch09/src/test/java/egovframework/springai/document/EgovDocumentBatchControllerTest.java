package egovframework.springai.document;

import egovframework.springai.document.batch.BatchJobStatus;
import egovframework.springai.document.batch.BatchProgressTracker;
import egovframework.springai.document.batch.DeadLetterStore;
import egovframework.springai.document.batch.DocumentBatchService;
import egovframework.springai.document.controller.EgovDocumentBatchController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 배치 접수와 상태 조회 API 검증. Redis와 LLM은 사용하지 않는다. */
@WebMvcTest(EgovDocumentBatchController.class)
@ContextConfiguration(classes = EgovDocumentBatchController.class)
class EgovDocumentBatchControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private DocumentBatchService batchService;
    @MockitoBean
    private BatchProgressTracker progressTracker;
    @MockitoBean
    private DeadLetterStore deadLetterStore;

    @Test
    @DisplayName("배치를 접수하면 202와 jobId를 반환한다")
    void acceptsBatch() throws Exception {
        when(batchService.submit(any())).thenReturn("job-1");

        mvc.perform(post("/api/v2/documents/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"documents": [{
                                  "documentId": "행안부-2026-0421",
                                  "title": "정보화사업 추진실적 제출 요청",
                                  "senderOrg": "행정안전부",
                                  "receivedDate": "2026-05-20",
                                  "body": "추진실적을 제출하여 주시기 바랍니다."
                                }]}"""))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.jobId").value("job-1"));
    }

    @Test
    @DisplayName("문서 목록이 비어 있으면 접수하지 않는다")
    void rejectsEmptyBatch() throws Exception {
        mvc.perform(post("/api/v2/documents/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documents\": []}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("목록에 빈 문서가 있으면 접수하지 않는다")
    void rejectsNullDocument() throws Exception {
        mvc.perform(post("/api/v2/documents/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documents\": [null]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("10,000건을 초과하면 접수하지 않는다")
    void rejectsTooManyDocuments() throws Exception {
        String document = """
                {"documentId": "D", "title": "제목", "senderOrg": "기관",
                 "receivedDate": "2026-05-20", "body": "본문"}""";
        String documents = String.join(",", Collections.nCopies(10_001, document));

        mvc.perform(post("/api/v2/documents/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documents\": [" + documents + "]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("진행 중인 배치는 finishedAt이 없어도 상태를 반환한다")
    void returnsStatusWhileRunning() throws Exception {
        when(progressTracker.snapshot("job-1")).thenReturn(new BatchJobStatus(
                "job-1", 10, 3, 0, "RUNNING", LocalDateTime.of(2026, 5, 20, 1, 0), null));

        mvc.perform(get("/api/v2/documents/batch/job-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RUNNING"))
                .andExpect(jsonPath("$.finishedAt").isEmpty());
    }
}
