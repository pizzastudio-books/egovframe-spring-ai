package egovframework.springai.minwon;

import egovframework.springai.minwon.rag.KeywordHybridRetriever;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 조항 번호와 조례명이 일치하는 청크를 앞에 배치하는지 검증한다. */
class KeywordHybridRetrieverTest {

    private final VectorStore vectorStore = mock(VectorStore.class);
    private final KeywordHybridRetriever retriever = new KeywordHybridRetriever(vectorStore);

    @Test
    @DisplayName("띄어 쓴 조항 번호도 메타데이터와 일치한다")
    void matchesArticleWithSpaces() {
        search(doc("a", "제1조", "주차장 조례"), doc("b", "제3조", "주차장 조례"));
        assertThat(firstId("제 3 조 내용을 알려 주세요")).isEqualTo("b");
    }

    @Test
    @DisplayName("제3조의2를 물으면 제3조보다 제3조의2를 먼저 반환한다")
    void matchesBranchArticle() {
        search(doc("a", "제3조", "주차장 조례"), doc("b", "제3조의2", "주차장 조례"));
        assertThat(firstId("제3조의2 내용을 알려 주세요")).isEqualTo("b");
    }

    @Test
    @DisplayName("제3조를 물으면 제3조의2는 우선하지 않는다")
    void doesNotBoostBranchArticleForParent() {
        search(doc("a", "제3조의2", "주차장 조례"), doc("b", "제3조", "주차장 조례"));
        assertThat(firstId("제3조 내용을 알려 주세요")).isEqualTo("b");
    }

    @Test
    @DisplayName("조례명의 공백이 달라도 일치한다")
    void matchesLawNameRegardlessOfSpaces() {
        search(doc("a", "제1조", "○○시 주차장 조례"), doc("b", "제1조", "○○시 자전거 이용 활성화 조례"));
        assertThat(firstId("자전거 이용 활성화 조례가 있나요?")).isEqualTo("b");
    }

    private void search(Document... docs) {
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(docs));
    }

    private String firstId(String query) {
        return retriever.retrieve(query, 1, null).get(0).getId();
    }

    private static Document doc(String id, String articleNumber, String lawId) {
        return new Document(id, "본문", Map.of("articleNumber", articleNumber, "lawId", lawId));
    }
}
