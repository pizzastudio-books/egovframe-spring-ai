package egovframework.springai.minwon;

import egovframework.springai.minwon.config.EgovMinwonProperties;
import egovframework.springai.minwon.prompt.MinwonPromptTemplates;
import egovframework.springai.minwon.rag.CitedAnswerService;
import egovframework.springai.minwon.rag.EgovMetadataFilterBuilder;
import egovframework.springai.minwon.rag.KeywordHybridRetriever;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 근거 인용 서비스의 개인정보 마스킹과 ChatClient 주입을 검증한다. */
class CitedAnswerServiceTest {

    @Test
    @DisplayName("검색 질의에는 마스킹한 질문을 사용한다")
    void searchesWithMaskedQuestion() {
        KeywordHybridRetriever retriever = mock(KeywordHybridRetriever.class);
        when(retriever.retrieve(any(), anyInt(), any())).thenReturn(List.of());

        try (var ctx = context(retriever)) {
            var answer = ctx.getBean(CitedAnswerService.class)
                    .reply("s1", "제 번호는 010-1234-5678입니다. 보관시설은 어디인가요?");
            assertThat(answer.status()).isEqualTo("NO_EVIDENCE");
        }

        ArgumentCaptor<String> query = ArgumentCaptor.forClass(String.class);
        verify(retriever).retrieve(query.capture(), anyInt(), any());
        assertThat(query.getValue()).doesNotContain("1234").contains("보관시설");
    }

    @Test
    @DisplayName("RAG Advisor가 없는 citedChatClient를 주입받는다")
    void usesDedicatedChatClient() {
        try (var ctx = context(mock(KeywordHybridRetriever.class))) {
            Object injected = ReflectionTestUtils.getField(
                    ctx.getBean(CitedAnswerService.class), "citedChatClient");
            assertThat(injected).isSameAs(ctx.getBean("citedChatClient"));
        }
    }

    private static AnnotationConfigApplicationContext context(KeywordHybridRetriever retriever) {
        var ctx = new AnnotationConfigApplicationContext();
        for (String name : List.of("citizenChatClient", "citedChatClient", "officerChatClient")) {
            ChatClient client = mock(ChatClient.class);
            ctx.registerBean(name, ChatClient.class, () -> client);
        }
        ctx.registerBean(KeywordHybridRetriever.class, () -> retriever);
        ctx.registerBean(EgovMetadataFilterBuilder.class);
        ctx.registerBean(MinwonPromptTemplates.class);
        ctx.registerBean(EgovMinwonProperties.class);
        ctx.registerBean(CitedAnswerService.class);
        ctx.refresh();
        return ctx;
    }
}
