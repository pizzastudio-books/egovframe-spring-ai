package egovframework.springai.document.domain;

import com.fasterxml.jackson.annotation.JsonCreator;

/**
 * 수신 공문의 큰 분류.
 *
 * <p>4장 {@code MinwonCategory}와 의도적으로 분리한다. 시민이 보낸 민원과
 * 다른 기관, 부서가 보낸 공문은 처리 흐름이 전혀 다르기 때문이다.
 *
 * <p>분류 기준은 공공기관 일선의 표준 분류(공문서 분류 코드)를 단순화한 것이다.
 * 실제 운영에선 기관별 표준 코드 체계를 우선 따르되, LLM 분류는 이 표 위에서
 * 라벨링하는 1차 보조 역할로 둔다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public enum DocumentCategory {

    /** 법령, 조례, 지침 시행 협조 요청: 가장 흔한 유형. */
    POLICY_COOPERATION("정책협조"),

    /** 예산, 결산, 계약 관련. */
    BUDGET("예산"),

    /** 인사, 복무, 교육 관련. */
    HR("인사복무"),

    /** 통계, 실태조사, 자료 제출 요청. */
    DATA_REQUEST("자료제출"),

    /** 회의, 행사, 간담회 참석 요청. */
    MEETING("회의참석"),

    /** 감사, 점검, 시정 명령. 최우선 처리. */
    AUDIT("감사점검"),

    /** 민원 이송: 우리 부서로 이관된 시민 민원. */
    MINWON_FORWARDED("민원이송"),

    /** 위 분류에 해당하지 않음. */
    OTHER("기타");

    private final String label;

    DocumentCategory(String label) {
        this.label = label;
    }

    /** LLM에 노출할 한국어 라벨. enum 이름이 아니라 이 라벨을 프롬프트에 주입한다. */
    public String label() {
        return label;
    }

    /**
     * LLM이 돌려준 한국어 라벨(또는 enum 이름)을 enum으로 매핑한다. Jackson이 구조화 응답을
     * 역직렬화할 때 사용한다. 표에 없는 값은 OTHER으로 폴백한다(LLM 환각 방어).
     */
    @JsonCreator
    public static DocumentCategory fromLabel(String raw) {
        if (raw == null) {
            return OTHER;
        }
        for (DocumentCategory c : values()) {
            if (c.label.equals(raw) || c.name().equalsIgnoreCase(raw)) {
                return c;
            }
        }
        return OTHER;
    }
}
