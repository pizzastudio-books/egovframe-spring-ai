package egovframework.springai.minwon;

import egovframework.springai.minwon.config.EgovMinwonProperties;
import egovframework.springai.minwon.prompt.MinwonPersona;
import egovframework.springai.minwon.prompt.MinwonPromptTemplates;
import egovframework.springai.minwon.service.EgovMinwonServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 3장 핵심 검증 — {@link EgovMinwonServiceImpl}의 페르소나 분기와 PromptTemplate
 * 렌더링이 정상 동작하는지 확인한다.
 *
 * <p>2장과 마찬가지로 실제 LLM은 호출하지 않는다. ChatClient의 fluent 체인을
 * 모킹해 다음을 검증한다:
 * <ul>
 *   <li>시민 호출 시 citizenChatClient만 사용되고 officerChatClient는 호출되지 않음</li>
 *   <li>민원관 호출 시 그 반대</li>
 *   <li>system 메시지에 기관명·전화·오늘 날짜가 포함됨</li>
 *   <li>user 메시지에 채널·카테고리 메타가 부착됨</li>
 *   <li>빈 질문은 IllegalArgumentException</li>
 * </ul>
 *
 * <p>본 챕터부터는 Mockito Extension을 직접 쓰지 않고 손으로 mock을 만든다.
 * @Qualifier 두 개를 명확히 다루기 위함이다.
 */
class EgovMinwonServiceMockTest {

    private ChatClient citizenChatClient;
    private ChatClient officerChatClient;
    private ChatClient.ChatClientRequestSpec citizenRequestSpec;
    private ChatClient.ChatClientRequestSpec officerRequestSpec;
    private ChatClient.CallResponseSpec citizenCallResponseSpec;
    private ChatClient.CallResponseSpec officerCallResponseSpec;

    private EgovMinwonServiceImpl service;

    @BeforeEach
    void setUp() {
        citizenChatClient = mock(ChatClient.class);
        officerChatClient = mock(ChatClient.class);
        citizenRequestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        officerRequestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        citizenCallResponseSpec = mock(ChatClient.CallResponseSpec.class);
        officerCallResponseSpec = mock(ChatClient.CallResponseSpec.class);

        // 시민 ChatClient fluent 체인을 설정한다. lenient()로 둬서
        // 한쪽 페르소나만 호출되는 시나리오에서 미사용 stubbing 경고를 막는다.
        lenient().when(citizenChatClient.prompt()).thenReturn(citizenRequestSpec);
        lenient().when(citizenRequestSpec.system(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(citizenRequestSpec);
        lenient().when(citizenRequestSpec.user(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(citizenRequestSpec);
        // 5장에서 추가된 .advisors(Consumer) 호출도 같은 spec을 반환하도록.
        lenient().when(citizenRequestSpec.advisors(org.mockito.ArgumentMatchers.any(java.util.function.Consumer.class)))
                .thenReturn(citizenRequestSpec);
        lenient().when(citizenRequestSpec.call()).thenReturn(citizenCallResponseSpec);
        lenient().when(citizenCallResponseSpec.content())
                .thenReturn("시민 응답입니다. 더 궁금하신 점이 있으시면 말씀해 주세요.");

        // 민원관 ChatClient
        lenient().when(officerChatClient.prompt()).thenReturn(officerRequestSpec);
        lenient().when(officerRequestSpec.system(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(officerRequestSpec);
        lenient().when(officerRequestSpec.user(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(officerRequestSpec);
        lenient().when(officerRequestSpec.advisors(org.mockito.ArgumentMatchers.any(java.util.function.Consumer.class)))
                .thenReturn(officerRequestSpec);
        lenient().when(officerRequestSpec.call()).thenReturn(officerCallResponseSpec);
        lenient().when(officerCallResponseSpec.content())
                .thenReturn("민원 요지: ... 본 초안은 검토 후 사용해 주십시오.");

        EgovMinwonProperties props = new EgovMinwonProperties();
        props.setOrgName("○○시청");
        props.setPhone("02-111-2222");
        props.setDefaultChannel("온라인");

        service = new EgovMinwonServiceImpl(
                citizenChatClient,
                officerChatClient,
                new MinwonPromptTemplates(),
                props
        );
    }

    @Test
    @DisplayName("시민 페르소나 호출은 citizenChatClient만 사용한다")
    void citizenPersonaCallUsesOnlyCitizenChatClient() {
        String answer = service.reply(MinwonPersona.CITIZEN, "sess-1",
                                      "주민등록증을 잃어버렸어요. 어떻게 해야 하나요?",
                                      "전화", "주민등록");

        assertThat(answer).contains("시민");
        verify(citizenChatClient).prompt();
        verify(officerChatClient, never()).prompt();
    }

    @Test
    @DisplayName("민원관 페르소나 호출은 officerChatClient만 사용한다")
    void officerPersonaCallUsesOnlyOfficerChatClient() {
        String answer = service.reply(MinwonPersona.OFFICER, null,
                                      "주민등록증 분실 회신 초안을 작성해 주세요.",
                                      "내부", "주민등록");

        assertThat(answer).contains("초안");
        verify(officerChatClient).prompt();
        verify(citizenChatClient, never()).prompt();
    }

    @Test
    @DisplayName("시스템 메시지에 기관명과 전화번호가 포함된다")
    void systemMessageIncludesAgencyNameAndPhone() {
        ArgumentCaptor<String> systemCaptor = ArgumentCaptor.forClass(String.class);
        when(citizenRequestSpec.system(systemCaptor.capture())).thenReturn(citizenRequestSpec);

        service.reply(MinwonPersona.CITIZEN, "sess-1", "동주민센터 위치 알려 주세요", null, null);

        String renderedSystem = systemCaptor.getValue();
        assertThat(renderedSystem)
                .contains("○○시청")
                .contains("02-111-2222")
                .contains("오늘은");
    }

    @Test
    @DisplayName("사용자 메시지에 채널과 카테고리 메타가 부착된다")
    void userMessageGetsChannelAndCategoryMetadata() {
        ArgumentCaptor<String> userCaptor = ArgumentCaptor.forClass(String.class);
        when(officerRequestSpec.user(userCaptor.capture())).thenReturn(officerRequestSpec);

        service.reply(MinwonPersona.OFFICER, null,
                      "기초연금 신청 절차 안내 초안", "방문", "복지");

        String renderedUser = userCaptor.getValue();
        assertThat(renderedUser)
                .contains("[상담 채널: 방문]")
                .contains("[추정 카테고리: 복지]")
                .contains("기초연금 신청 절차 안내 초안");
    }

    @Test
    @DisplayName("채널이 없으면 기본 채널이 사용된다")
    void defaultChannelIsUsedWhenChannelMissing() {
        ArgumentCaptor<String> userCaptor = ArgumentCaptor.forClass(String.class);
        when(citizenRequestSpec.user(userCaptor.capture())).thenReturn(citizenRequestSpec);

        service.reply(MinwonPersona.CITIZEN, "sess-1",
                      "쓰레기 종량제 봉투는 어디서 사나요?", null, null);

        assertThat(userCaptor.getValue()).contains("[상담 채널: 온라인]");
    }

    @Test
    @DisplayName("빈 질문은 IllegalArgumentException을 던진다")
    void blankQuestionThrowsIllegalArgument() {
        assertThatThrownBy(() -> service.reply(MinwonPersona.CITIZEN, null, "", "전화", "주민등록"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> service.reply(MinwonPersona.OFFICER, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("페르소나가 null이면 시민으로 폴백한다")
    void nullPersonaFallsBackToCitizen() {
        service.reply(null, "sess-1", "민방위 훈련 일정 알려 주세요", null, null);

        verify(citizenChatClient).prompt();
        verify(officerChatClient, never()).prompt();
    }

    @Test
    @DisplayName("시민 호출 시 sessionId가 advisor 파라미터로 전달된다")
    void citizenCallPassesSessionIdToAdvisor() {
        // 5장 신규 — sessionId가 advisors(Consumer)로 전달되는지 확인.
        service.reply(MinwonPersona.CITIZEN, "session-abc-123",
                      "민방위 훈련 일정", null, null);

        verify(citizenRequestSpec).advisors(org.mockito.ArgumentMatchers.any(java.util.function.Consumer.class));
    }

    @Test
    @DisplayName("민원관 호출 시 sessionId는 무시된다 advisor 전달 없음")
    void officerCallIgnoresSessionId() {
        // 5장 신규 — 민원관은 ChatMemory가 없으므로 advisors() 호출이 일어나지 않는다.
        service.reply(MinwonPersona.OFFICER, "session-abc-123",
                      "회신 초안", null, null);

        verify(officerRequestSpec, never()).advisors(org.mockito.ArgumentMatchers.any(java.util.function.Consumer.class));
    }
}
