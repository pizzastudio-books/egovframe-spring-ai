package egovframework.springai.minwon.rag;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 시맨틱(임베딩) + 키워드(조항, 법령명 매칭) 결합 하이브리드 검색.
 *
 * <p>이 장의 단순화된 하이브리드 검색:
 * <ol>
 *   <li><strong>시맨틱 검색</strong>: pgvector에서 임베딩 유사도 topK*2</li>
 *   <li><strong>키워드 부스트</strong>: 사용자 질의에 "제3조", "○○ 조례" 같은 명시적
 *       토큰이 있으면, 메타데이터 articleNumber, lawId가 일치하는 결과의 가중치를
 *       상위로 올림 (단순 셔플 not 가중치 산식)</li>
 *   <li>중복 제거 후 topK개 반환</li>
 * </ol>
 *
 * <p>이 구현은 Elasticsearch + BM25 같은 본격 하이브리드 검색보다 단순하지만,
 * 한국어 행정 도메인에서는 효과가 매우 크다. 시민이 자연스럽게 "○○ 조례 제3조"
 * 같은 토큰을 함께 쓰는 경우가 많기 때문.
 *
 * <p>본격 하이브리드(BM25 결합)는 7장 본문의 박스 비교에서 다룬다. Elasticsearch
 * 추가는 운영팀 부담이 커서 이 장 코드에선 채택하지 않았다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KeywordHybridRetriever {

    /** 조항 마커: "제3조", "제 3 조", "제3조의2"를 찾는다. */
    private static final Pattern ARTICLE_REF = Pattern.compile("제\\s?\\d+\\s?조(?:의\\s?\\d+)?");

    /** 법령명 마커: "○○ 조례", "OO조례". 단순 휴리스틱. */
    private static final Pattern LAW_REF = Pattern.compile("([가-힣A-Za-z○]+\\s*조례)");

    private final VectorStore vectorStore;

    public List<Document> retrieve(String query, int topK, Filter.Expression filter) {
        // 1) 시맨틱 검색: topK의 2배를 가져와서 부스트 후 슬라이스
        SearchRequest.Builder reqBuilder = SearchRequest.builder()
                .query(query)
                .topK(topK * 2)
                .similarityThreshold(0.4);
        if (filter != null) {
            reqBuilder.filterExpression(filter);
        }

        List<Document> semantic = vectorStore.similaritySearch(reqBuilder.build());

        if (semantic == null || semantic.isEmpty()) {
            return List.of();
        }

        // 2) 키워드 부스트: 질의에 명시된 조항, 법령이 메타와 매칭되는 청크를 상위로
        String articleHint = stripWhitespace(extractFirst(ARTICLE_REF, query));
        String lawHint = stripWhitespace(extractFirst(LAW_REF, query));

        Map<String, Document> boosted = new LinkedHashMap<>();
        List<Document> rest = new ArrayList<>();

        for (Document doc : semantic) {
            String docArticle = String.valueOf(doc.getMetadata().getOrDefault("articleNumber", ""));
            String docLaw = String.valueOf(doc.getMetadata().getOrDefault("lawId", ""));

            boolean hitArticle = articleHint != null
                    && articleHint.equals(stripWhitespace(docArticle));
            boolean hitLaw = lawHint != null
                    && stripWhitespace(docLaw).contains(lawHint);

            if (hitArticle || hitLaw) {
                boosted.put(doc.getId(), doc);
            } else {
                rest.add(doc);
            }
        }

        List<Document> result = new ArrayList<>(boosted.values());
        for (Document doc : rest) {
            if (!boosted.containsKey(doc.getId())) {
                result.add(doc);
            }
            if (result.size() >= topK) break;
        }

        log.debug("하이브리드 검색 — semantic={}, boosted={}, final={}",
                  semantic.size(), boosted.size(), Math.min(result.size(), topK));

        return result.size() > topK ? result.subList(0, topK) : result;
    }

    private static String extractFirst(Pattern p, String text) {
        var m = p.matcher(text);
        return m.find() ? m.group() : null;
    }

    private static String stripWhitespace(String s) {
        return s == null ? null : s.replaceAll("\\s+", "");
    }
}
