package egovframework.springai.agent.react;

/**
 * ReAct 루프가 최대 스텝을 초과했거나 무한 루프로 판정되어 중단할 때 던지는 예외.
 *
 * <p>본 예외 메시지는 LLM에 텍스트로 흐른다. 한국어로 작성해 두면 LLM이 사용자에게
 * "더 이상 진행이 어렵습니다"라고 자연스럽게 안내한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public class ReactLoopAbortException extends RuntimeException {

    public ReactLoopAbortException(String message) {
        super(message);
    }
}
