package egovframework.springai.agent.react;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * ReAct 루프 제어 설정.
 *
 * <p>운영 도입 시 {@code application.yml}의 {@code egov.react.*} 키로 조정한다.
 * <ul>
 *   <li>{@code max-steps} — 한 요청당 도구 호출 최대 횟수. 기본 6.</li>
 *   <li>{@code max-repeated-calls} — 같은 도구+인자가 N회 연속이면 루프 판정. 기본 3.</li>
 * </ul>
 *
 * <p>본 챕터 기본값 결정 근거:
 * <ul>
 *   <li>max-steps=6: 부서별 비교 같은 가장 복잡한 시나리오가 보통 4~5스텝.
 *       6이면 여유 있고, 토큰 비용 폭증을 막는 안전선.</li>
 *   <li>max-repeated-calls=3: LLM이 같은 도구를 2번 부르는 건 정상(재확인). 3번부터
 *       의도 오류 가능성이 매우 높다.</li>
 * </ul>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@ConfigurationProperties(prefix = "egov.react")
public class ReactProperties {

    private int maxSteps = 6;
    private int maxRepeatedCalls = 3;

    public int getMaxSteps() { return maxSteps; }
    public void setMaxSteps(int maxSteps) { this.maxSteps = maxSteps; }

    public int getMaxRepeatedCalls() { return maxRepeatedCalls; }
    public void setMaxRepeatedCalls(int maxRepeatedCalls) { this.maxRepeatedCalls = maxRepeatedCalls; }
}
