package egovframework.springai.minwon.domain;

/**
 * ○○시청 담당 부서.
 *
 * <p>본 enum은 1차 응대 분류기가 "어느 부서로 보낼지"를 결정하는 타깃이다.
 * 실제 시청 부서 체계는 100개 이상이지만, 본 서적은 학습 부담을 줄이기 위해
 * 8개 대표 부서로 단순화한다.
 *
 * <p>운영 환경에서는 인사·조직 시스템에서 부서 코드를 동기화하는 것이 일반적이다.
 * eGovFrame 공통컴포넌트 중 {@code orgManage}(조직관리) 모듈을 통합 지점으로
 * 권장한다 — 부서 개편이 빈번한 공공 조직의 특성상 enum 하드코딩은 부적절하다.
 *
 * <p>그러나 학습 단계에서는 enum의 명확성이 도움이 되므로 본 챕터는 enum을
 * 사용한다. 10장에서 외부 부서 마스터 데이터와 동기화하는 패턴을 다룬다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public enum Department {

    MINWON_PASSPORT("민원여권과"),
    WELFARE_POLICY("복지정책과"),
    TAX_OFFICE("세무과"),
    ENVIRONMENT_HYGIENE("환경위생과"),
    URBAN_PLANNING("도시계획과"),
    TRAFFIC_ADMIN("교통행정과"),
    ECONOMY_JOBS("일자리경제과"),
    GENERAL_AFFAIRS("총무과");

    private final String label;

    Department(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Department fromLabel(String raw) {
        if (raw == null) {
            return GENERAL_AFFAIRS;
        }
        String trimmed = raw.trim();
        for (Department d : values()) {
            if (d.label.equals(trimmed) || d.name().equalsIgnoreCase(trimmed)) {
                return d;
            }
        }
        return GENERAL_AFFAIRS;
    }

    /**
     * 카테고리 → 기본 부서 매핑.
     *
     * <p>LLM의 부서 추정이 누락되었거나 알 수 없는 부서를 반환했을 때의 폴백.
     * 실제 시청에서는 이런 매핑이 자주 변하므로, 본 함수도 6장에서 {@code yml}
     * 설정 기반으로 이전된다.
     */
    public static Department defaultFor(MinwonCategory category) {
        if (category == null) {
            return GENERAL_AFFAIRS;
        }
        return switch (category) {
            case RESIDENT_REGISTRATION -> MINWON_PASSPORT;
            case WELFARE -> WELFARE_POLICY;
            case TAX -> TAX_OFFICE;
            case ENVIRONMENT -> ENVIRONMENT_HYGIENE;
            case CONSTRUCTION -> URBAN_PLANNING;
            case TRAFFIC -> TRAFFIC_ADMIN;
            case ECONOMY -> ECONOMY_JOBS;
            case OTHER -> GENERAL_AFFAIRS;
        };
    }
}
