package egovframework.springai.minwon;

import egovframework.springai.minwon.config.EgovMinwonProperties;
import egovframework.springai.minwon.domain.Department;
import egovframework.springai.minwon.domain.MinwonCategory;
import egovframework.springai.minwon.domain.MinwonClassification;
import egovframework.springai.minwon.domain.Priority;
import egovframework.springai.minwon.prompt.MinwonPromptTemplates;
import egovframework.springai.minwon.service.ClassificationFailedException;
import egovframework.springai.minwon.service.EgovMinwonClassifyServiceImpl;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 4장 분류 서비스 검증.
 *
 * <p>본 테스트는 LLM 호출 없이 다음을 검증한다:
 * <ul>
 *   <li>정상 JSON 응답 → MinwonClassification으로 매핑</li>
 *   <li>한국어 라벨이 enum으로 안전 변환됨</li>
 *   <li>JSON 파싱 실패 시 재시도</li>
 *   <li>검증 실패 시 재시도</li>
 *   <li>최대 재시도 후에도 실패 시 ClassificationFailedException</li>
 * </ul>
 */
class EgovMinwonClassifyServiceMockTest {

    private ChatClient classifierChatClient;
    private ChatClient.ChatClientRequestSpec requestSpec;
    private ChatClient.CallResponseSpec callResponseSpec;
    private EgovMinwonClassifyServiceImpl service;

    @BeforeEach
    void setUp() {
        classifierChatClient = mock(ChatClient.class);
        requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        callResponseSpec = mock(ChatClient.CallResponseSpec.class);

        lenient().when(classifierChatClient.prompt()).thenReturn(requestSpec);
        lenient().when(requestSpec.system(anyString())).thenReturn(requestSpec);
        lenient().when(requestSpec.user(anyString())).thenReturn(requestSpec);
        lenient().when(requestSpec.call()).thenReturn(callResponseSpec);

        EgovMinwonProperties props = new EgovMinwonProperties();
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        service = new EgovMinwonClassifyServiceImpl(
                classifierChatClient,
                new MinwonPromptTemplates(),
                props,
                validator
        );
    }

    @Test
    @DisplayName("정상 JSON 응답을 MinwonClassification으로 매핑한다")
    void mapsValidJsonToMinwonClassification() {
        // given
        String validJson = """
                {
                  "summary": "쓰레기 미수거 민원",
                  "category": "환경위생",
                  "priority": "보통",
                  "departmentCandidates": ["환경위생과"],
                  "confidence": 0.9,
                  "draftReply": "안녕하세요. 쓰레기 미수거에 대해 ..."
                }
                """;
        when(callResponseSpec.content()).thenReturn(validJson);

        // when
        MinwonClassification result = service.classify("쓰레기가 며칠째 안 수거되고 있어요.");

        // then
        assertThat(result.getSummary()).contains("쓰레기");
        assertThat(result.getCategory()).isEqualTo("환경위생");
        assertThat(result.getPriority()).isEqualTo("보통");
        assertThat(result.getDepartmentCandidates()).containsExactly("환경위생과");
        assertThat(result.getConfidence()).isEqualTo(0.9);

        // enum 변환도 검증
        assertThat(result.categoryAsEnum()).isEqualTo(MinwonCategory.ENVIRONMENT);
        assertThat(result.priorityAsEnum()).isEqualTo(Priority.NORMAL);
        assertThat(result.departmentCandidatesAsEnum())
                .containsExactly(Department.ENVIRONMENT_HYGIENE);
    }

    @Test
    @DisplayName("시스템 메시지에 분류 enum 라벨이 모두 포함된다")
    void systemMessageIncludesAllClassificationEnumLabels() {
        // given
        ArgumentCaptor<String> systemCaptor = ArgumentCaptor.forClass(String.class);
        when(requestSpec.system(systemCaptor.capture())).thenReturn(requestSpec);
        when(callResponseSpec.content()).thenReturn(validClassificationJson());

        // when
        service.classify("쓰레기 수거 문의");

        // then
        String renderedSystem = systemCaptor.getValue();
        // 모든 카테고리 라벨이 시스템 메시지에 들어 있어야 한다
        for (MinwonCategory c : MinwonCategory.values()) {
            assertThat(renderedSystem).contains(c.label());
        }
        // BeanOutputConverter의 format도 포함되어야 한다 (JSON 스키마)
        assertThat(renderedSystem).contains("summary");
        assertThat(renderedSystem).contains("category");
        assertThat(renderedSystem).contains("priority");
    }

    @Test
    @DisplayName("JSON 파싱 실패 시 재시도한다")
    void retriesOnJsonParseFailure() {
        // given — 첫 호출은 잘못된 JSON, 두 번째는 정상
        when(callResponseSpec.content())
                .thenReturn("이건 JSON이 아닙니다")
                .thenReturn(validClassificationJson());

        // when
        MinwonClassification result = service.classify("기초연금 신청 어디서 하나요?");

        // then
        assertThat(result).isNotNull();
        // 호출이 2번 일어났는지 확인
        verify(classifierChatClient, times(2)).prompt();
    }

    @Test
    @DisplayName("검증 실패 시 재시도한다")
    void retriesOnValidationFailure() {
        // given — 첫 호출은 필수 필드 누락, 두 번째는 정상
        String invalidJson = """
                {
                  "summary": "",
                  "category": "복지",
                  "priority": "보통",
                  "departmentCandidates": ["복지정책과"]
                }
                """;
        when(callResponseSpec.content())
                .thenReturn(invalidJson)
                .thenReturn(validClassificationJson());

        // when
        MinwonClassification result = service.classify("기초연금 신청 절차");

        // then
        assertThat(result).isNotNull();
        verify(classifierChatClient, times(2)).prompt();
    }

    @Test
    @DisplayName("최대 재시도 횟수 초과 시 ClassificationFailedException을 던진다")
    void throwsClassificationFailedWhenMaxRetriesExceeded() {
        // given — 매번 잘못된 응답
        when(callResponseSpec.content()).thenReturn("이건 JSON이 아닙니다");

        // when / then
        assertThatThrownBy(() -> service.classify("아무 민원이나"))
                .isInstanceOf(ClassificationFailedException.class);

        // 초기 호출 + 재시도 2회 = 총 3회
        verify(classifierChatClient, times(3)).prompt();
    }

    @Test
    @DisplayName("빈 본문은 IllegalArgumentException을 던진다")
    void blankBodyThrowsIllegalArgument() {
        assertThatThrownBy(() -> service.classify(""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.classify(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static String validClassificationJson() {
        return """
                {
                  "summary": "쓰레기 미수거 민원",
                  "category": "환경위생",
                  "priority": "보통",
                  "departmentCandidates": ["환경위생과"],
                  "confidence": 0.9,
                  "draftReply": "안녕하세요. 쓰레기 미수거에 대해 ..."
                }
                """;
    }
}
