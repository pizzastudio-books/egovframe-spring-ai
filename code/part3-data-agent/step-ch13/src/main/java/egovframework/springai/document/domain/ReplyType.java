package egovframework.springai.document.domain;

import com.fasterxml.jackson.annotation.JsonCreator;

/**
 * 수신 공문에 대한 회신 유형.
 *
 * <p>회신 여부 결정은 분류 결과에서 가장 책임이 큰 필드다. 실무에서 "회신 필요"
 * 라벨이 잘못 붙으면 다른 부서가 받기까지 며칠 늦어지고, "회신 불필요" 라벨이
 * 잘못 붙으면 시한을 넘기는 사고로 이어진다. 본 enum의 각 라벨은 처리 SLA가
 * 다르므로 분류 정확도가 매우 중요하다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public enum ReplyType {

    /** 회신이 필수다. 시한(replyDueDate)을 함께 명시해야 한다. */
    REPLY_REQUIRED("회신필수"),

    /** 회신은 선택이지만, 받은 사실은 알려야 한다(접수통보). */
    ACKNOWLEDGE("접수통보"),

    /** 정보 공유 목적이라 회신 불필요. */
    INFO_ONLY("참고통보"),

    /** 우리 부서 소관이 아니므로 이송 대상이다. */
    FORWARD("이송");

    private final String label;

    ReplyType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /**
     * LLM이 돌려준 한국어 라벨(또는 enum 이름)을 enum으로 매핑한다. Jackson이 구조화 응답을
     * 역직렬화할 때 사용한다. 표에 없는 값은 ACKNOWLEDGE으로 폴백한다(LLM 환각 방어).
     */
    @JsonCreator
    public static ReplyType fromLabel(String raw) {
        if (raw == null) {
            return ACKNOWLEDGE;
        }
        for (ReplyType c : values()) {
            if (c.label.equals(raw) || c.name().equalsIgnoreCase(raw)) {
                return c;
            }
        }
        return ACKNOWLEDGE;
    }
}
