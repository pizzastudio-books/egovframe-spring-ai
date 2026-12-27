package egovframework.springai.minwon;

import egovframework.springai.minwon.controller.EgovRetrievalInspectController;
import egovframework.springai.minwon.rag.EgovMetadataFilterBuilder;
import egovframework.springai.minwon.rag.KeywordHybridRetriever;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 검색 결과 조회 API의 개인정보 마스킹 검증. */
class EgovRetrievalInspectControllerTest {

    @Test
    @DisplayName("검색 질의에는 마스킹한 질문을 사용한다")
    void searchesWithMaskedQuestion() {
        KeywordHybridRetriever retriever = mock(KeywordHybridRetriever.class);
        when(retriever.retrieve(any(), anyInt(), any())).thenReturn(List.of());

        new EgovRetrievalInspectController(retriever, new EgovMetadataFilterBuilder())
                .inspect("제 번호는 010-1234-5678입니다. 보관시설은 어디인가요?", 4, null);

        ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
        verify(retriever).retrieve(query.capture(), anyInt(), any());
        assertThat(query.getValue()).doesNotContain("1234").contains("보관시설");
    }
}
