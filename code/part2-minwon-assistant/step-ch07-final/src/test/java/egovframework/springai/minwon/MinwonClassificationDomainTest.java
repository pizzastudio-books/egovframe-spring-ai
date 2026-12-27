package egovframework.springai.minwon;

import egovframework.springai.minwon.domain.Department;
import egovframework.springai.minwon.domain.MinwonCategory;
import egovframework.springai.minwon.domain.MinwonClassification;
import egovframework.springai.minwon.domain.Priority;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 도메인 enum과 {@link MinwonClassification}의 매핑 함수를 검증한다.
 *
 * <p>LLM이 한국어 라벨로 답하든, enum 이름(예: WELFARE)으로 답하든,
 * 알 수 없는 값으로 답하든 모두 안전하게 enum으로 변환되는지가 핵심이다.
 */
class MinwonClassificationDomainTest {

    @Test
    @DisplayName("한국어 라벨로부터 카테고리 enum이 매핑된다")
    void categoryEnumMapsFromKoreanLabel() {
        assertThat(MinwonCategory.fromLabel("주민등록"))
                .isEqualTo(MinwonCategory.RESIDENT_REGISTRATION);
        assertThat(MinwonCategory.fromLabel("환경위생"))
                .isEqualTo(MinwonCategory.ENVIRONMENT);
    }

    @Test
    @DisplayName("enum 이름으로부터도 카테고리가 매핑된다")
    void categoryMapsFromEnumName() {
        assertThat(MinwonCategory.fromLabel("WELFARE"))
                .isEqualTo(MinwonCategory.WELFARE);
        // 대소문자 무시
        assertThat(MinwonCategory.fromLabel("welfare"))
                .isEqualTo(MinwonCategory.WELFARE);
    }

    @Test
    @DisplayName("알 수 없는 카테고리는 OTHER로 폴백한다")
    void unknownCategoryFallsBackToOther() {
        assertThat(MinwonCategory.fromLabel("LLM이_지어낸_카테고리"))
                .isEqualTo(MinwonCategory.OTHER);
        assertThat(MinwonCategory.fromLabel(null))
                .isEqualTo(MinwonCategory.OTHER);
    }

    @Test
    @DisplayName("알 수 없는 우선순위는 NORMAL로 폴백한다")
    void unknownPriorityFallsBackToNormal() {
        // 보수적 기본값 — 잘못 분류된 민원이 자동 에스컬레이션 되지 않게.
        assertThat(Priority.fromLabel("이상한라벨"))
                .isEqualTo(Priority.NORMAL);
        assertThat(Priority.fromLabel(null))
                .isEqualTo(Priority.NORMAL);
    }

    @Test
    @DisplayName("카테고리별 기본 부서 매핑이 정확하다")
    void defaultDepartmentMappingPerCategoryIsCorrect() {
        assertThat(Department.defaultFor(MinwonCategory.RESIDENT_REGISTRATION))
                .isEqualTo(Department.MINWON_PASSPORT);
        assertThat(Department.defaultFor(MinwonCategory.WELFARE))
                .isEqualTo(Department.WELFARE_POLICY);
        assertThat(Department.defaultFor(MinwonCategory.ENVIRONMENT))
                .isEqualTo(Department.ENVIRONMENT_HYGIENE);
    }

    @Test
    @DisplayName("departmentCandidates가 비어있으면 카테고리 기본 부서로 폴백한다")
    void emptyDepartmentCandidatesFallBackToCategoryDefault() {
        MinwonClassification c = new MinwonClassification();
        c.setCategory("복지");
        c.setDepartmentCandidates(null);

        List<Department> result = c.departmentCandidatesAsEnum();

        assertThat(result).containsExactly(Department.WELFARE_POLICY);
    }

    @Test
    @DisplayName("모든 카테고리에 기본 부서 매핑이 존재한다")
    void everyCategoryHasDefaultDepartment() {
        // switch 표현식의 exhaustiveness 컴파일 보장 외에도, 런타임 검증으로 한 번 더.
        for (MinwonCategory c : MinwonCategory.values()) {
            assertThat(Department.defaultFor(c))
                    .as("카테고리 %s의 기본 부서가 정의되어 있어야 한다", c)
                    .isNotNull();
        }
    }
}
