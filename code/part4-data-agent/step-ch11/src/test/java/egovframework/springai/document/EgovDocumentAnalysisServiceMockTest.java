package egovframework.springai.document;

import egovframework.springai.document.domain.DocumentAnalysis;
import egovframework.springai.document.domain.DocumentCategory;
import egovframework.springai.document.domain.OfficialDocument;
import egovframework.springai.document.domain.ReplyType;
import egovframework.springai.document.prompt.DocumentPromptTemplates;
import egovframework.springai.document.service.DocumentAnalysisException;
import egovframework.springai.document.service.EgovDocumentAnalysisServiceImpl;
import egovframework.springai.minwon.config.EgovMinwonProperties;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 8장 공문 분석 서비스 검증.
 *
 * <p>2부 4장 모의 테스트 패턴을 그대로 따른다. LLM 호출 없이 다음을 검증한다.
 * <ul>
 *   <li>정상 JSON → DocumentAnalysis 매핑</li>
 *   <li>시스템 메시지에 enum 라벨과 JSON 스키마가 주입됨</li>
 *   <li>JSON 파싱 실패 시 재시도</li>
 *   <li>내부 일관성 위반 시 재시도</li>
 *   <li>최대 재시도 후에도 실패 시 DocumentAnalysisException</li>
 * </ul>
 */
class EgovDocumentAnalysisServiceMockTest {

    private ChatClient analysisChatClient;
    private ChatClient.ChatClientRequestSpec requestSpec;
    private ChatClient.CallResponseSpec callResponseSpec;
    private EgovDocumentAnalysisServiceImpl service;

    @BeforeEach
    void setUp() {
        analysisChatClient = mock(ChatClient.class);
        requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        callResponseSpec = mock(ChatClient.CallResponseSpec.class);

        lenient().when(analysisChatClient.prompt()).thenReturn(requestSpec);
        lenient().when(requestSpec.system(anyString())).thenReturn(requestSpec);
        lenient().when(requestSpec.user(anyString())).thenReturn(requestSpec);
        lenient().when(requestSpec.call()).thenReturn(callResponseSpec);

        EgovMinwonProperties props = new EgovMinwonProperties();
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        service = new EgovDocumentAnalysisServiceImpl(
                analysisChatClient,
                new DocumentPromptTemplates(),
                props,
                validator
        );
    }

    @Test
    @DisplayName("정상 JSON 응답을 DocumentAnalysis로 매핑한다")
    void mapsValidJsonToDocumentAnalysis() {
        when(callResponseSpec.content()).thenReturn(validAnalysisJson());

        DocumentAnalysis result = service.analyze(sampleDocument());

        assertThat(result.category()).isEqualTo(DocumentCategory.DATA_REQUEST);
        assertThat(result.summary()).contains("정보화");
        assertThat(result.keyDecisions()).hasSize(1);
        assertThat(result.replyType()).isEqualTo(ReplyType.REPLY_REQUIRED);
        assertThat(result.replyDueDate()).isEqualTo("2026-06-30");
        assertThat(result.departmentCandidates()).hasSize(1);
        assertThat(result.departmentCandidates().get(0).departmentName())
                .isEqualTo("정보화담당관실");
    }

    @Test
    @DisplayName("시스템 메시지에 카테고리와 회신유형 라벨이 모두 포함된다")
    void systemMessageIncludesCategoryAndReplyTypeLabels() {
        ArgumentCaptor<String> systemCaptor = ArgumentCaptor.forClass(String.class);
        when(requestSpec.system(systemCaptor.capture())).thenReturn(requestSpec);
        when(callResponseSpec.content()).thenReturn(validAnalysisJson());

        service.analyze(sampleDocument());

        String renderedSystem = systemCaptor.getValue();
        for (DocumentCategory c : DocumentCategory.values()) {
            assertThat(renderedSystem).contains(c.label());
        }
        for (ReplyType r : ReplyType.values()) {
            assertThat(renderedSystem).contains(r.label());
        }
        // JSON 스키마 핵심 필드도 포함되어야 함
        assertThat(renderedSystem)
                .contains("category")
                .contains("summary")
                .contains("departmentCandidates");
    }

    @Test
    @DisplayName("잘못된 JSON 후 정상 응답이면 재시도하여 성공한다")
    void retriesAndSucceedsAfterMalformedJson() {
        when(callResponseSpec.content())
                .thenReturn("이건 JSON이 아닙니다")
                .thenReturn(validAnalysisJson());

        DocumentAnalysis result = service.analyze(sampleDocument());

        assertThat(result).isNotNull();
        verify(analysisChatClient, times(2)).prompt();
    }

    @Test
    @DisplayName("내부일관성 위반 응답은 재시도한다")
    void retriesOnInternalConsistencyViolation() {
        // FORWARD인데 후보가 2개 → isInternallyConsistent false → 재시도
        String inconsistentJson = """
                {
                  "category": "민원이송",
                  "summary": "어떤 공문",
                  "keyDecisions": [],
                  "replyType": "이송",
                  "replyDueDate": null,
                  "departmentCandidates": [
                    {"departmentName": "부서A", "reason": "사유A", "confidence": 0.6},
                    {"departmentName": "부서B", "reason": "사유B", "confidence": 0.4}
                  ],
                  "confidence": 0.5
                }
                """;
        when(callResponseSpec.content())
                .thenReturn(inconsistentJson)
                .thenReturn(validAnalysisJson());

        DocumentAnalysis result = service.analyze(sampleDocument());

        assertThat(result).isNotNull();
        verify(analysisChatClient, times(2)).prompt();
    }

    @Test
    @DisplayName("최대 재시도 횟수 초과시 DocumentAnalysisException을 던진다")
    void throwsDocumentAnalysisExceptionWhenMaxRetriesExceeded() {
        when(callResponseSpec.content()).thenReturn("이건 JSON이 아닙니다");

        assertThatThrownBy(() -> service.analyze(sampleDocument()))
                .isInstanceOf(DocumentAnalysisException.class);

        // 처음 1회 + 재시도 2회 = 총 3회
        verify(analysisChatClient, times(3)).prompt();
    }

    @Test
    @DisplayName("입력 공문 검증실패시 IllegalArgumentException")
    void invalidOfficialDocumentThrowsIllegalArgument() {
        OfficialDocument invalid = new OfficialDocument(
                "", "", "", null, null, "", null
        );
        assertThatThrownBy(() -> service.analyze(invalid))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static OfficialDocument sampleDocument() {
        return new OfficialDocument(
                "행안부-2026-0421",
                "정보화사업 추진실적 자료 제출 요청",
                "행정안전부 정보화기획과",
                LocalDate.of(2026, 5, 20),
                LocalDate.of(2026, 5, 20),
                "2026년 6월 30일까지 자료를 제출하여 주시기 바랍니다.",
                List.of("서식.hwp")
        );
    }

    private static String validAnalysisJson() {
        return """
                {
                  "category": "자료제출",
                  "summary": "행정안전부가 2026년 정보화사업 추진실적을 6월 30일까지 제출 요청.",
                  "keyDecisions": [
                    {"description": "정보화사업 추진실적 작성서식에 따라 자료 제출", "dueDate": "2026-06-30"}
                  ],
                  "replyType": "회신필수",
                  "replyDueDate": "2026-06-30",
                  "departmentCandidates": [
                    {"departmentName": "정보화담당관실", "reason": "정보화사업 주관 부서", "confidence": 0.95}
                  ],
                  "confidence": 0.9
                }
                """;
    }
}
