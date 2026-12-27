package egovframework.springai.agent.react;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * ReAct {@link ReactProperties} 빈 등록 진입점.
 *
 * <p>이 장은 명시적 {@code @EnableConfigurationProperties}를 둔다.
 * 2, 3부의 패턴(`EgovMinwonConfig`)과 동일.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Configuration
@EnableConfigurationProperties(ReactProperties.class)
public class ReactConfig {
}
