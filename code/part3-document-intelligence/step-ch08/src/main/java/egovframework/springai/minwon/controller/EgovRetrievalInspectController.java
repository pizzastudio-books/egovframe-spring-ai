package egovframework.springai.minwon.controller;

import egovframework.springai.minwon.advisor.PiiMaskAdvisor;
import egovframework.springai.minwon.rag.EgovMetadataFilterBuilder;
import egovframework.springai.minwon.rag.KeywordHybridRetriever;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 7장: RAG 검색 결과를 LLM 호출 없이 미리 들여다보는 디버깅 엔드포인트.
 *
 * <p>운영 RAG 품질 개선의 가장 흔한 작업 흐름:
 * <ol>
 *   <li>"이 질문에 챗봇이 잘못 답했다" 보고 접수</li>
 *   <li>같은 질문으로 본 엔드포인트 호출 → 검색 결과 청크, 메타, 유사도 확인</li>
 *   <li>청크가 잘못 잡혔으면 청킹, 임베딩 모델 점검</li>
 *   <li>청크는 맞는데 답이 틀리면 프롬프트, LLM 점검</li>
 * </ol>
 *
 * <p>운영에서는 본 엔드포인트를 인증, 인가로 보호한다. 이 장은 학습용으로 열어 둔다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@RestController
@RequestMapping("/api/v1/minwon/retrieval")
@RequiredArgsConstructor
public class EgovRetrievalInspectController {

    private final KeywordHybridRetriever retriever;
    private final EgovMetadataFilterBuilder filterBuilder;

    @GetMapping("/inspect")
    public Map<String, Object> inspect(@RequestParam("q") String question,
                                       @RequestParam(value = "topK", defaultValue = "4") int topK,
                                       @RequestParam(value = "department", required = false) String department) {

        List<Document> hits = retriever.retrieve(
                PiiMaskAdvisor.maskPii(question),
                topK,
                filterBuilder.citizenDefault(department)
        );

        return Map.of(
                "query", question,
                "topK", topK,
                "department", department == null ? "" : department,
                "hitCount", hits.size(),
                "hits", hits.stream().map(d -> Map.of(
                        "id", d.getId(),
                        "metadata", d.getMetadata(),
                        "textPreview", preview(d.getText(), 200)
                )).toList()
        );
    }

    private static String preview(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
