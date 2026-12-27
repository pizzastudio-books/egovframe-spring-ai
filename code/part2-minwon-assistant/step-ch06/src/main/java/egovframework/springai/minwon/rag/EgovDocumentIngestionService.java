package egovframework.springai.minwon.rag;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 행정문서를 pgvector VectorStore로 적재한다.
 *
 * <p>이 서비스의 책임:
 * <ol>
 *   <li>입력 형식별 텍스트 추출 (PDF, plain text)</li>
 *   <li>{@link KoreanChunker}로 한국어 친화 청킹</li>
 *   <li>메타데이터(법령ID, 시행일, 소관부처) 부착</li>
 *   <li>VectorStore에 일괄 적재</li>
 * </ol>
 *
 * <p>이 장은 HWP를 직접 다루지 않는다. 본문 5절에서 한컴 SDK / hwp-converter /
 * pyhwp 비교만 다루고, 실제 적재는 한컴오피스 외부 변환 → PDF 또는 텍스트로 표준화
 * 한 뒤 이 서비스로 보내는 패턴을 권장한다.
 *
 * <p>적재 결과는 멱등이 아니다. 같은 문서를 두 번 적재하면 중복이 생긴다.
 * 운영에서는 sha256 해시를 메타에 부착해 중복 검출하는 패턴을 권장. 이 장은
 * 학습용 단순화.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EgovDocumentIngestionService {

    private final VectorStore vectorStore;
    private final KoreanChunker chunker;

    /**
     * 텍스트 문자열을 적재한다. 조례, 공지 등 사내 시스템에서 직접 가져오는 케이스.
     *
     * @param body     본문
     * @param metadata 메타데이터 (예: {"lawId": "서울특별시 자전거 이용 활성화 조례", "effectiveDate": "2024-03-01"})
     * @return 적재된 청크 수
     */
    public int ingestText(String body, Map<String, Object> metadata) {
        List<Document> chunks = chunker.chunk(body, metadata);
        if (chunks.isEmpty()) {
            log.warn("적재할 청크가 없습니다. metadata={}", metadata);
            return 0;
        }
        log.info("문서 적재 시작 — chunkCount={}, metadata={}", chunks.size(), metadata);
        vectorStore.add(chunks);
        log.info("문서 적재 완료 — chunkCount={}", chunks.size());
        return chunks.size();
    }

    /**
     * PDF 파일을 적재한다.
     *
     * <p>Spring AI {@link PagePdfDocumentReader}로 페이지별 텍스트 추출 후, 한 페이지를
     * 다시 청킹한다. 페이지 = 청크는 아니다. 페이지가 길면 추가 분할이 필요하다.
     *
     * @param pdfResource PDF Resource (Classpath/FileSystem/Url 모두 가능)
     * @param metadata    문서 메타
     * @return 적재된 청크 수
     */
    public int ingestPdf(Resource pdfResource, Map<String, Object> metadata) {
        PagePdfDocumentReader reader = new PagePdfDocumentReader(pdfResource);
        List<Document> pageDocs = reader.get();

        // 페이지별 텍스트를 KoreanChunker로 한 번 더 청킹.
        // PDF의 표, 각주 등은 이 장 범위 밖이라 단순 텍스트 처리.
        List<Document> chunks = pageDocs.stream()
                .flatMap(page -> {
                    Map<String, Object> chunkMeta = new HashMap<>(metadata);
                    chunkMeta.putAll(page.getMetadata());
                    return chunker.chunk(page.getText(), chunkMeta).stream();
                })
                .collect(Collectors.toList());

        if (chunks.isEmpty()) {
            log.warn("PDF 적재할 청크가 없습니다. metadata={}", metadata);
            return 0;
        }
        log.info("PDF 적재 시작 — pageCount={}, chunkCount={}, metadata={}",
                 pageDocs.size(), chunks.size(), metadata);
        vectorStore.add(chunks);
        log.info("PDF 적재 완료 — chunkCount={}", chunks.size());
        return chunks.size();
    }
}
