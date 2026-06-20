package egovframework.springai.agent.react;

import java.util.List;

/**
 * 멀티스텝 ReAct 에이전트.
 *
 * <p>11장 단일 라운드와 비교한 차이:
 * <ul>
 *   <li>응답에 의사결정 트레이스({@link ReactStepRecord} 리스트)가 포함된다.</li>
 *   <li>최대 스텝/반복 호출 가드가 적용된다.</li>
 * </ul>
 *
 * @author egovframe-springai
 * @since 1.0
 */
public interface EgovReactAgentService {

    /**
     * 사용자 질문을 받아 멀티스텝 추론 후 응답 + 트레이스를 반환한다.
     *
     * @param question 자연어 질문
     * @return 응답 본문 + 의사결정 트레이스
     */
    Result ask(String question);

    /**
     * @param answer 최종 자연어 응답
     * @param steps  ReAct 트레이스(시간순)
     * @param aborted 루프 가드로 중단되었는지 (false면 정상 종료)
     */
    record Result(String answer, List<ReactStepRecord> steps, boolean aborted) {
    }
}
