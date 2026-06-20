package egovframework.springai.agent.auth;

/**
 * 도구 호출 권한이 거절된 경우 LLM에 전달되는 예외.
 *
 * <p>Spring AI의 Tool Calling은 도구 메서드가 throw한 예외를 LLM에게 텍스트로
 * 전달한다. 본 예외 메시지가 LLM의 다음 추론 단계에 입력되므로, 메시지를 사람이
 * 이해할 수 있는 한국어로 두는 편이 자연스럽다 — LLM이 사용자에게 "권한이 없습니다"
 * 같은 응답을 자연스럽게 만들어 준다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public class ToolAccessDeniedException extends RuntimeException {

    public ToolAccessDeniedException(String toolName, ToolPermission required, String userId) {
        super("권한이 부족하여 도구를 실행할 수 없습니다. tool=" + toolName
                + ", required=" + required.name() + ", user=" + userId);
    }
}
