package egovframework.springai.agent.service;

/**
 * 행정 에이전트 서비스 — 사용자 질문을 받아 적절한 도구를 LLM이 선택·호출하도록 한 뒤
 * 최종 응답을 만든다.
 *
 * <p>본 챕터의 단계: 단일 라운드 Tool Calling.
 * <ul>
 *   <li>1라운드: LLM이 도구 1개를 부른다(또는 부르지 않는다).</li>
 *   <li>도구 결과가 시스템 메시지에 자동 부착된다.</li>
 *   <li>LLM이 최종 자연어 응답을 만든다.</li>
 * </ul>
 *
 * <p>12장에서 본 인터페이스는 그대로 두고 구현체만 ReAct 멀티스텝으로 교체한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public interface EgovAgentService {

    /**
     * 사용자 질문을 받아 에이전트 응답을 반환한다.
     *
     * @param question 사용자 질문(한국어 평서문)
     * @return 자연어 응답
     */
    String ask(String question);
}
