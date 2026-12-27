package egovframework.springai.minwon.controller;

import egovframework.springai.minwon.rag.EgovDocumentIngestionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * RAG 문서 적재 컨트롤러.
 *
 * <p>두 개 엔드포인트:
 * <ul>
 *   <li>{@code POST /api/v1/minwon/rag/ingest/text}: 본문 직접 적재</li>
 *   <li>{@code POST /api/v1/minwon/rag/ingest/pdf}: PDF 파일 경로 적재</li>
 * </ul>
 *
 * <p>이 컨트롤러는 운영보다 학습, POC에 가깝다. 운영에서는 배치 잡(8장), 이벤트
 * 트리거(예: 조례 갱신 알림), 파일 업로드 인터페이스가 추가된다. 이 장은
 * 시민 챗봇의 RAG 동작 시연이 목적이다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/minwon/rag/ingest")
@RequiredArgsConstructor
public class EgovRagIngestController {

    private final EgovDocumentIngestionService ingestionService;

    @PostMapping("/text")
    public Map<String, Object> ingestText(@Valid @RequestBody TextIngestRequest request) {
        Map<String, Object> metadata = new HashMap<>(request.metadata() == null
                ? Map.of()
                : request.metadata());
        if (!metadata.containsKey("source")) {
            metadata.put("source", "text-api");
        }

        int chunkCount = ingestionService.ingestText(request.body(), metadata);
        return Map.of(
                "status", "ok",
                "chunkCount", chunkCount,
                "metadata", metadata
        );
    }

    @PostMapping("/pdf")
    public Map<String, Object> ingestPdf(@Valid @RequestBody PdfIngestRequest request) {
        Resource resource;
        if (request.path().startsWith("classpath:")) {
            resource = new ClassPathResource(request.path().substring("classpath:".length()));
        } else {
            resource = new FileSystemResource(request.path());
        }

        Map<String, Object> metadata = new HashMap<>(request.metadata() == null
                ? Map.of()
                : request.metadata());
        if (!metadata.containsKey("source")) {
            metadata.put("source", request.path());
        }

        int chunkCount = ingestionService.ingestPdf(resource, metadata);
        return Map.of(
                "status", "ok",
                "chunkCount", chunkCount,
                "metadata", metadata
        );
    }

    public record TextIngestRequest(
            @NotBlank(message = "body는 비어 있을 수 없습니다.") String body,
            Map<String, Object> metadata
    ) {}

    public record PdfIngestRequest(
            @NotBlank(message = "path는 비어 있을 수 없습니다.") String path,
            Map<String, Object> metadata
    ) {}
}
