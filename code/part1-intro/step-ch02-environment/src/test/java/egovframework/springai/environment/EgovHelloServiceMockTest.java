package egovframework.springai.environment;

import egovframework.springai.environment.service.EgovHelloService;
import egovframework.springai.environment.service.EgovHelloServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 2장 핵심 검증 — {@link EgovHelloServiceImpl}이 ChatClient의 fluent API를
 * 올바른 순서로 호출하는지, 입력 검증이 동작하는지를 확인한다.
 *
 * <p>본 테스트는 의도적으로 <strong>실제 LLM API를 호출하지 않는다</strong>:
 * <ul>
 *   <li>비용 발생 회피</li>
 *   <li>망분리/외부망 어느 환경에서도 통과해야 함</li>
 *   <li>CI에서 재현 가능해야 함</li>
 * </ul>
 *
 * <p>ChatClient의 fluent 빌더 호출 체인이 길어서 Mock 설정도 조금 길다.
 * 다음 챕터에서는 이런 보일러플레이트를 줄이기 위해 테스트 유틸을 도입한다.
 */
@ExtendWith(MockitoExtension.class)
class EgovHelloServiceMockTest {

    @Mock
    private ChatClient chatClient;

    @InjectMocks
    private EgovHelloServiceImpl egovHelloService;

    @Test
    @DisplayName("사용자 메시지에 대한 LLM 응답을 그대로 반환한다")
    void returnsLlmResponseForUserMessageAsIs() {
        // given — ChatClient fluent 체인을 모킹
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec callResponseSpec = mock(ChatClient.CallResponseSpec.class);

        lenient().when(chatClient.prompt()).thenReturn(requestSpec);
        lenient().when(requestSpec.user("주민등록증 재발급 절차를 알려주세요")).thenReturn(requestSpec);
        lenient().when(requestSpec.call()).thenReturn(callResponseSpec);
        when(callResponseSpec.content()).thenReturn("주민등록증 재발급 절차 안내입니다. ...");

        // when
        String answer = egovHelloService.reply("주민등록증 재발급 절차를 알려주세요");

        // then
        assertThat(answer).contains("주민등록증");
    }

    @Test
    @DisplayName("사용자 메시지가 비어 있으면 IllegalArgumentException을 던진다")
    void blankUserMessageThrowsIllegalArgument() {
        assertThatThrownBy(() -> egovHelloService.reply(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("사용자 메시지가 비어 있습니다");

        assertThatThrownBy(() -> egovHelloService.reply(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
