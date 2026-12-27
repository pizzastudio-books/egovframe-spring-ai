package egovframework.springai.minwon;

import egovframework.springai.minwon.rag.KoreanChunker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link KoreanChunker}의 청킹 정책을 검증한다.
 */
class KoreanChunkerTest {

    private final KoreanChunker chunker = new KoreanChunker();

    @Test
    @DisplayName("조문이 있는 본문은 조항별로 분할된다")
    void bodyWithArticlesIsSplitByArticle() {
        String text = """
                제1조(목적) 이 조례는 ○○시 자전거 이용 활성화에 필요한 사항을 정한다.
                제2조(정의) 이 조례에서 사용하는 용어의 뜻은 다음과 같다.
                ① 자전거란 ...
                제3조(자전거도로) ① 시장은 자전거도로를 정비한다.
                ② 자전거도로의 폭은 ...
                """;

        List<Document> chunks = chunker.chunk(text, Map.of("lawId", "○○시 자전거 조례"));

        assertThat(chunks).hasSize(3);
        assertThat(chunks.get(0).getMetadata().get("articleNumber")).isEqualTo("제1조");
        assertThat(chunks.get(0).getMetadata().get("articleTitle")).isEqualTo("목적");
        assertThat(chunks.get(1).getMetadata().get("articleNumber")).isEqualTo("제2조");
        assertThat(chunks.get(2).getMetadata().get("articleNumber")).isEqualTo("제3조");

        // 모든 청크에 원본 메타가 부착되어야 한다
        for (Document c : chunks) {
            assertThat(c.getMetadata()).containsKey("lawId");
            assertThat(c.getMetadata().get("docType")).isEqualTo("law");
        }
    }

    @Test
    @DisplayName("제3조의2 같은 가지 조항은 별도 청크로 분할된다")
    void branchArticleIsSplitSeparately() {
        String text = """
                제1조(목적) 이 조례는 자전거 이용에 필요한 사항을 정한다.
                제3조(시장의 책무) 시장은 자전거도로를 정비한다.
                제3조의2(위탁) 시장은 보관시설 운영을 위탁할 수 있다.
                """;

        List<Document> chunks = chunker.chunk(text, Map.of("lawId", "○○시 자전거 조례"));

        assertThat(chunks).hasSize(3);
        assertThat(chunks.get(2).getMetadata().get("articleNumber")).isEqualTo("제3조의2");
        assertThat(chunks.get(2).getMetadata().get("articleTitle")).isEqualTo("위탁");
    }

    @Test
    @DisplayName("조문이 없는 일반 문서는 크기 기준으로 분할된다")
    void plainDocumentWithoutArticlesIsSplitBySize() {
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < 100; i++) {
            body.append("이것은 일반 안내문의 한 문장입니다. ");
        }

        List<Document> chunks = chunker.chunk(body.toString(), Map.of("source", "안내문"));

        assertThat(chunks.size()).isGreaterThan(1);
        for (Document c : chunks) {
            assertThat(c.getText().length()).isLessThanOrEqualTo(KoreanChunker.TARGET_CHUNK_SIZE + 50);
            assertThat(c.getMetadata().get("docType")).isEqualTo("general");
        }
    }

    @Test
    @DisplayName("빈 본문은 빈 리스트를 반환한다")
    void emptyBodyReturnsEmptyList() {
        assertThat(chunker.chunk("", Map.of())).isEmpty();
        assertThat(chunker.chunk(null, Map.of())).isEmpty();
    }
}
