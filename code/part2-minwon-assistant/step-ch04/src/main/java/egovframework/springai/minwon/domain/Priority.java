package egovframework.springai.minwon.domain;

/**
 * 민원의 처리 우선순위.
 *
 * <p>본 우선순위는 LLM이 민원 본문을 읽고 판단한다. 자동 판단의 정확도는 100%가
 * 아니므로, 운영에서는 사람의 검토 단계(Human-in-the-loop)가 필수다.
 * 8장에서 이 검토 UI 패턴을 본격적으로 다룬다.
 *
 * <p>본 enum의 ordinal 순서(URGENT > HIGH > NORMAL > LOW)는 코드 안에서
 * 정렬·비교에 직접 활용된다. 향후 값 추가 시 순서가 의미를 잃지 않도록 주의한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public enum Priority {

    /** 긴급 — 인명·안전·법적 시한 임박 등. 즉시 담당자에게 에스컬레이션. */
    URGENT("긴급"),

    /** 높음 — 24시간 이내 회신 필요. */
    HIGH("높음"),

    /** 보통 — 정상 업무일 내 회신. */
    NORMAL("보통"),

    /** 낮음 — 단순 정보 확인. */
    LOW("낮음");

    private final String label;

    Priority(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /**
     * LLM의 한국어 응답(예: "긴급", "URGENT")에서 안전 매핑.
     * 알 수 없는 값은 NORMAL로 폴백 — 가장 보수적인 기본값.
     */
    public static Priority fromLabel(String raw) {
        if (raw == null) {
            return NORMAL;
        }
        String trimmed = raw.trim();
        for (Priority p : values()) {
            if (p.label.equals(trimmed) || p.name().equalsIgnoreCase(trimmed)) {
                return p;
            }
        }
        return NORMAL;
    }
}
