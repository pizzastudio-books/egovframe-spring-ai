package egovframework.springai.agent.react;

import java.time.LocalDateTime;

/**
 * ReAct 1스텝(Thought-Action-Observation)의 기록.
 *
 * <p>이름은 ReAct 표준 용어를 그대로 사용한다. 이 책 독자가 외부 자료를 찾을 때
 * 친숙하도록.
 *
 * <p>이 장은 LLM의 명시적 "thought" 텍스트를 캡처하진 않는다(Spring AI 1.0.x의
 * 자동 도구 호출 흐름에서 thought를 분리 노출하지 않음). 대신 "도구 선택"이 곧
 * thought의 결과물이라 보고, toolName + arguments로 thought를 간접 표현한다.
 *
 * <p>운영 콘솔에서 본 record 리스트를 시간순으로 표시하면 "에이전트가 무엇을
 * 생각했는지" 트레이스가 한 화면에 모인다. 감사, 재현, 디버그에 결정적이다.
 *
 * @param stepNumber     1부터 시작하는 순번
 * @param toolName       호출된 도구 이름
 * @param arguments      도구 매개변수의 문자열 요약
 * @param observation    도구 반환값의 문자열 요약(또는 예외 메시지)
 * @param success        예외 없이 끝났는지
 * @param latencyMs      도구 호출 지연
 * @param at             호출 시각
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record ReactStepRecord(
        int stepNumber,
        String toolName,
        String arguments,
        String observation,
        boolean success,
        long latencyMs,
        LocalDateTime at
) {
}
