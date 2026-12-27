package egovframework.springai.minwon.prompt;

/**
 * 3장에서 도입하는 두 가지 페르소나.
 *
 * <p>이 책 2부의 핵심 도메인은 "○○시청 민원실"이다. 같은 LLM이라도
 * 응답 대상이 누구냐에 따라 톤, 전제, 정중함의 강도가 달라야 한다.
 *
 * <ul>
 *   <li>{@link #CITIZEN}: 60대 어르신을 포함한 일반 시민. 행정 용어를 풀어 설명.</li>
 *   <li>{@link #OFFICER}: 민원실 1차 응대 공무원. 회신 초안의 격식체, 간결성 우선.</li>
 * </ul>
 *
 * <p>두 페르소나는 {@code system message} 한 줄로 분리한다. 같은 ChatModel, 같은
 * 사용자 입력이라도, ChatClient 빈을 어느 쪽으로 받느냐에 따라 응답 톤이 바뀐다.
 * 이것이 PromptTemplate과 페르소나 분리의 가장 단순한 시연이다.
 *
 * <p>4장에서는 {@code MinwonCategory}, {@code Priority}, {@code Department}로
 * 분류 도메인 객체가 추가되지만, 본 enum 자체는 2부 전 장에서 동일하게 유지된다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public enum MinwonPersona {

    /**
     * 시민 페르소나. 60대 어르신을 포함한 일반 시민이 묻는 상황을 가정한다.
     * 응답 톤: 친절, 풀어 설명, 예시 중심.
     */
    CITIZEN("citizen"),

    /**
     * 민원관 페르소나. 민원실 1차 응대 공무원이 회신 초안 작성을 위해 묻는 상황.
     * 응답 톤: 격식체, 간결, 근거 표현 우선.
     */
    OFFICER("officer");

    private final String code;

    MinwonPersona(String code) {
        this.code = code;
    }

    /**
     * REST API 경로, 로그, 환경변수 등에서 사용할 짧은 코드.
     * "CITIZEN" enum 그대로보다 "citizen"이 외부 노출에 자연스럽다.
     */
    public String code() {
        return code;
    }

    /**
     * 외부 입력값(쿼리스트링 등)을 안전하게 enum으로 매핑한다.
     * 알 수 없는 값은 시민(CITIZEN)으로 폴백한다. 이 책에서는 시민 페르소나가
     * 더 보수적이고 안전한 기본값이다.
     */
    public static MinwonPersona fromCode(String raw) {
        if (raw == null) {
            return CITIZEN;
        }
        for (MinwonPersona p : values()) {
            if (p.code.equalsIgnoreCase(raw.trim())) {
                return p;
            }
        }
        return CITIZEN;
    }
}
