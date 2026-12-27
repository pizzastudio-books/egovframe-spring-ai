package egovframework.springai.minwon.domain;

/**
 * ○○시청 민원의 1차 분류 카테고리.
 *
 * <p>본 카테고리는 4장에서 도입하지만 2부 전체에서 동일하게 유지된다.
 * 카테고리 추가/제거 시 다음을 함께 고려한다:
 * <ul>
 *   <li>{@link Department}의 매핑 관계 (예: 주민등록 → 민원여권과)</li>
 *   <li>6장 RAG의 카테고리별 메타데이터 필터</li>
 *   <li>7장 하이브리드 검색의 필터 키</li>
 * </ul>
 *
 * <p>현실의 시청 분류는 수십 개에 이르지만, 학습 부담을 줄이기 위해 이 책은
 * 8개로 제한한다. 운영 환경에서는 행정안전부의 "통합 민원 분류" 코드체계를
 * 가져와 매핑하는 패턴을 권장한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public enum MinwonCategory {

    /** 주민등록, 전입신고, 인감 등 신분, 등본 관련 */
    RESIDENT_REGISTRATION("주민등록"),

    /** 기초연금, 복지카드, 복지시설 등 사회복지 관련 */
    WELFARE("복지"),

    /** 지방세, 재산세, 취득세 등 세무 관련 */
    TAX("세무"),

    /** 쓰레기, 재활용, 환경개선 등 환경위생 관련 */
    ENVIRONMENT("환경위생"),

    /** 도로, 건설, 도시계획 등 토목, 건축 관련 */
    CONSTRUCTION("건설·도시"),

    /** 교통, 주차, 운전면허 등 교통 관련 */
    TRAFFIC("교통"),

    /** 일자리, 창업, 소상공인 지원 등 경제 관련 */
    ECONOMY("경제·일자리"),

    /** 어느 카테고리에도 해당하지 않거나 분류 불가 */
    OTHER("기타");

    private final String label;

    MinwonCategory(String label) {
        this.label = label;
    }

    /**
     * 시민에게 노출할 한국어 라벨. enum 이름(영문 대문자)은 시스템 내부용,
     * label은 화면, 로그, LLM 응답에 그대로 사용한다.
     */
    public String label() {
        return label;
    }

    /**
     * LLM 응답에 자주 등장하는 한국어 라벨(또는 짧은 변형)을 enum으로 안전 매핑.
     * 알 수 없는 라벨은 {@link #OTHER}로 폴백.
     */
    public static MinwonCategory fromLabel(String raw) {
        if (raw == null) {
            return OTHER;
        }
        String trimmed = raw.trim();
        for (MinwonCategory c : values()) {
            if (c.label.equals(trimmed) || c.name().equalsIgnoreCase(trimmed)) {
                return c;
            }
        }
        return OTHER;
    }
}
