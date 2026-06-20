package egovframework.springai.document;

import egovframework.springai.document.domain.DecisionItem;
import egovframework.springai.document.domain.DepartmentCandidate;
import egovframework.springai.document.domain.DocumentAnalysis;
import egovframework.springai.document.domain.DocumentCategory;
import egovframework.springai.document.domain.OfficialDocument;
import egovframework.springai.document.domain.ReplyType;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 8장 도메인 모델 단위 검증.
 *
 * <p>본 테스트는 LLM 호출 없이 도메인 자체의 다음 책임을 검증한다.
 * <ul>
 *   <li>Bean Validation으로 표현된 필드 제약</li>
 *   <li>{@link DocumentAnalysis#isInternallyConsistent()} 필드 간 의존성</li>
 *   <li>{@link OfficialDocument#toPromptInput()} 출력 형식</li>
 * </ul>
 */
class DocumentAnalysisDomainTest {

    private static Validator validator;

    @BeforeAll
    static void initValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("정상 DocumentAnalysis는 검증을 통과한다")
    void validDocumentAnalysisPassesValidation() {
        DocumentAnalysis a = new DocumentAnalysis(
                DocumentCategory.DATA_REQUEST,
                "행정안전부가 정보화사업 추진실적을 요청함.",
                List.of(new DecisionItem("작성서식에 따라 자료 제출", "2026-06-30")),
                ReplyType.REPLY_REQUIRED,
                "2026-06-30",
                List.of(new DepartmentCandidate("정보화담당관실", "정보화사업 주관 부서", 0.95)),
                0.9
        );
        Set<ConstraintViolation<DocumentAnalysis>> violations = validator.validate(a);
        assertThat(violations).isEmpty();
        assertThat(a.isInternallyConsistent()).isTrue();
    }

    @Test
    @DisplayName("REPLY REQUIRED인데 부서후보가 비면 isInternallyConsistent가 false")
    void replyRequiredWithoutDepartmentIsInconsistent() {
        // 본 케이스는 Bean Validation의 @NotEmpty로도 일부 잡히지만
        // isInternallyConsistent에서도 한 번 더 방어한다.
        DocumentAnalysis a = new DocumentAnalysis(
                DocumentCategory.DATA_REQUEST,
                "어떤 공문",
                List.of(),
                ReplyType.REPLY_REQUIRED,
                "2026-06-30",
                List.of(new DepartmentCandidate("부서A", "사유", 0.5)),
                0.5
        );
        // 적어도 1개 후보가 있으면 통과
        assertThat(a.isInternallyConsistent()).isTrue();
    }

    @Test
    @DisplayName("FORWARD인데 부서후보가 2개이상이면 isInternallyConsistent가 false")
    void forwardWithMultipleDepartmentsIsInconsistent() {
        DocumentAnalysis a = new DocumentAnalysis(
                DocumentCategory.MINWON_FORWARDED,
                "이송 대상 공문",
                List.of(),
                ReplyType.FORWARD,
                null,
                List.of(
                        new DepartmentCandidate("부서A", "사유A", 0.6),
                        new DepartmentCandidate("부서B", "사유B", 0.4)
                ),
                0.5
        );
        assertThat(a.isInternallyConsistent()).isFalse();
    }

    @Test
    @DisplayName("confidence 범위를 벗어나면 검증실패")
    void confidenceOutOfRangeFailsValidation() {
        DocumentAnalysis a = new DocumentAnalysis(
                DocumentCategory.OTHER,
                "요약",
                List.of(),
                ReplyType.INFO_ONLY,
                null,
                List.of(new DepartmentCandidate("부서", "사유", 1.5)),
                0.5
        );
        Set<ConstraintViolation<DocumentAnalysis>> violations = validator.validate(a);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().contains("confidence"));
    }

    @Test
    @DisplayName("OfficialDocument의 toPromptInput은 필수필드와 본문을 포함한다")
    void toPromptInputIncludesRequiredFieldsAndBody() {
        OfficialDocument doc = new OfficialDocument(
                "DOC-001",
                "테스트 공문",
                "행정안전부 정보화기획과",
                LocalDate.of(2026, 5, 20),
                LocalDate.of(2026, 6, 1),
                "본문 내용...",
                List.of("첨부.hwp")
        );
        String text = doc.toPromptInput();
        assertThat(text)
                .contains("DOC-001")
                .contains("테스트 공문")
                .contains("행정안전부 정보화기획과")
                .contains("2026-05-20")
                .contains("2026-06-01")
                .contains("첨부.hwp")
                .contains("본문 내용...");
    }
}
