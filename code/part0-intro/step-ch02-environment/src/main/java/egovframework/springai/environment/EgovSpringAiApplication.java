package egovframework.springai.environment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 2장 첫 완결형 프로젝트의 진입점.
 *
 * <p>본 클래스는 의도적으로 가장 단순한 형태로 둔다. eGovFrame 공통컴포넌트의
 * {@code @ComponentScan} 확장이나 추가 설정은 다음 챕터부터 점진 도입한다.
 *
 * <p>실행 방법:
 * <pre>
 *   ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev      # 외부 LLM 사용
 *   ./mvnw spring-boot:run -Dspring-boot.run.profiles=airgap   # 망분리 모드 (Ollama)
 * </pre>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@SpringBootApplication
public class EgovSpringAiApplication {

    public static void main(String[] args) {
        SpringApplication.run(EgovSpringAiApplication.class, args);
    }
}
