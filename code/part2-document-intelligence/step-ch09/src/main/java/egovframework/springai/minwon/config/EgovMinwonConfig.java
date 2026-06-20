package egovframework.springai.minwon.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 1부 민원 어시스턴트의 ConfigurationProperties 활성화 지점.
 *
 * <p>{@code @ConfigurationProperties}만으로는 빈이 등록되지 않는다.
 * {@code @EnableConfigurationProperties}를 통해 명시적으로 활성화해야 한다.
 * {@code @Component}를 직접 붙이는 방법도 있지만, 본 서적은 명시적 등록을 선호한다 —
 * 어떤 Properties 빈이 활성화되는지 한 곳에 모이도록.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Configuration
@EnableConfigurationProperties(EgovMinwonProperties.class)
public class EgovMinwonConfig {
}
