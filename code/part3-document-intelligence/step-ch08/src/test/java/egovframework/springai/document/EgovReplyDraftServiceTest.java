package egovframework.springai.document;

import egovframework.springai.document.domain.DocumentAnalysis;
import egovframework.springai.document.domain.OfficialDocument;
import egovframework.springai.document.prompt.DocumentPromptTemplates;
import egovframework.springai.document.service.EgovReplyDraftServiceImpl;
import egovframework.springai.minwon.config.EgovMinwonProperties;
import egovframework.springai.minwon.rag.EgovMetadataFilterBuilder;
import egovframework.springai.minwon.rag.KeywordHybridRetriever;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 답신 초안의 근거 검색에 사용하는 질의의 개인정보 마스킹 검증. LLM은 호출하지 않는다. */
class EgovReplyDraftServiceTest {

    @Test
    @DisplayName("공문 제목과 요약을 마스킹해 근거를 검색한다")
    void searchesWithMaskedTitleAndSummary() {
        KeywordHybridRetriever retriever = mock(KeywordHybridRetriever.class);
        when(retriever.retrieve(any(), anyInt(), any())).thenReturn(List.of());
        OfficialDocument document = mock(OfficialDocument.class);
        when(document.title()).thenReturn("보관시설 설치 요청(연락처 010-1234-5678)");
        DocumentAnalysis analysis = mock(DocumentAnalysis.class, RETURNS_DEEP_STUBS);
        when(analysis.summary()).thenReturn("담당자 이메일은 kildong@example.com");

        new EgovReplyDraftServiceImpl(mock(ChatClient.class, RETURNS_DEEP_STUBS), retriever,
                new EgovMetadataFilterBuilder(), new DocumentPromptTemplates(), new EgovMinwonProperties())
                .draft(document, analysis);

        ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
        verify(retriever).retrieve(query.capture(), anyInt(), any());
        assertThat(query.getValue())
                .contains("보관시설 설치 요청")
                .doesNotContain("1234")
                .doesNotContain("kildong");
    }
}
