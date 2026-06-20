package egovframework.springai.minwon.rag;

import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDate;

/**
 * pgvector 검색에 부착할 메타데이터 필터를 빌드한다.
 *
 * <p>본 빌더가 풀려는 문제:
 * <ul>
 *   <li>특정 법령에 한정한 검색 (예: "자전거 조례 안에서만")</li>
 *   <li>시행일 기준으로 폐지된 조항 제외</li>
 *   <li>특정 부서 소관 자료만 검색</li>
 * </ul>
 *
 * <p>Spring AI의 {@link FilterExpressionBuilder}는 SQL과 유사한 DSL로 메타 필터를
 * 표현한다. pgvector 백엔드는 이를 JSONB 쿼리로 변환한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Component
public class EgovMetadataFilterBuilder {

    /**
     * 일반적인 시민 질의 시 자동 적용할 기본 필터.
     *
     * <p>현재 유효한 조항만 본다 — 시행일이 오늘 이전이면서 폐지일이 없거나
     * 폐지일이 오늘 이후인 자료.
     *
     * <p>pgvector 메타 필터는 NULL 비교가 까다롭다. 본 빌더는 단순화를 위해
     * {@code expirationDate == null} 케이스를 별도 OR로 처리하지 않고,
     * {@code effectiveDate <= today} 조건만 적용한다. 운영에선 폐지일까지 포함한
     * 더 정확한 표현식으로 보강한다.
     *
     * @return Filter 표현식 (null이면 필터 미적용)
     */
    public Filter.Expression currentlyEffective() {
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        String today = LocalDate.now().toString();

        return b.lte("effectiveDate", today).build();
    }

    /**
     * 특정 법령에 한정한 검색.
     *
     * @param lawId 법령 ID (예: "○○시 자전거 이용 활성화 조례")
     * @return Filter 표현식
     */
    public Filter.Expression byLaw(String lawId) {
        if (!StringUtils.hasText(lawId)) {
            return null;
        }
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        return b.eq("lawId", lawId).build();
    }

    /**
     * 특정 부서 소관 자료만 검색.
     */
    public Filter.Expression byDepartment(String department) {
        if (!StringUtils.hasText(department)) {
            return null;
        }
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        return b.eq("department", department).build();
    }

    /**
     * 시민 페르소나 기본 필터 + 특정 카테고리(부서) 조합.
     */
    public Filter.Expression citizenDefault(String departmentOrNull) {
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        String today = LocalDate.now().toString();

        if (StringUtils.hasText(departmentOrNull)) {
            return b.and(
                    b.lte("effectiveDate", today),
                    b.eq("department", departmentOrNull)
            ).build();
        }
        return b.lte("effectiveDate", today).build();
    }
}
