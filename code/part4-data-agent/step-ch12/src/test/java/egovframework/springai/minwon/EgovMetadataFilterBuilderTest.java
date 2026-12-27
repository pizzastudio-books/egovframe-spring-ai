package egovframework.springai.minwon;

import egovframework.springai.minwon.rag.EgovMetadataFilterBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.springframework.ai.vectorstore.filter.Filter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link EgovMetadataFilterBuilder}가 만드는 필터 표현식의 구조를 검증한다.
 */
class EgovMetadataFilterBuilderTest {

    private final EgovMetadataFilterBuilder builder = new EgovMetadataFilterBuilder();

    @Test
    @DisplayName("현재 유효 필터는 effectiveDate LTE 조건이다")
    void currentlyEffectiveFilterUsesEffectiveDateLte() {
        Filter.Expression expr = builder.currentlyEffective();
        assertThat(expr).isNotNull();
        assertThat(expr.type()).isEqualTo(Filter.ExpressionType.LTE);
    }

    @Test
    @DisplayName("빈 lawId는 null을 반환한다")
    void emptyLawIdReturnsNull() {
        assertThat(builder.byLaw(null)).isNull();
        assertThat(builder.byLaw("")).isNull();
        assertThat(builder.byLaw("   ")).isNull();
    }

    @Test
    @DisplayName("빈 department는 null을 반환한다")
    void emptyDepartmentReturnsNull() {
        assertThat(builder.byDepartment(null)).isNull();
        assertThat(builder.byDepartment("")).isNull();
    }

    @Test
    @DisplayName("citizenDefault는 department 없을 때 단일 조건이다")
    void citizenDefaultIsSingleConditionWithoutDepartment() {
        Filter.Expression expr = builder.citizenDefault(null);
        assertThat(expr.type()).isEqualTo(Filter.ExpressionType.LTE);
    }

    @Test
    @DisplayName("citizenDefault는 department 있을 때 AND 조건이다")
    void citizenDefaultIsAndConditionWithDepartment() {
        Filter.Expression expr = builder.citizenDefault("도로교통과");
        assertThat(expr.type()).isEqualTo(Filter.ExpressionType.AND);
    }
}
