package egovframework.springai.minwon;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 진입점 — 1부 민원 어시스턴트 + 2부 공문서 인텔리전스 공용.
 *
 * <p>8장에서 새 도메인 패키지 {@code egovframework.springai.document}가 추가되었다.
 * {@code @SpringBootApplication}의 기본 스캔 범위는 본 클래스의 패키지인
 * {@code egovframework.springai.minwon} 이하이므로, 새 패키지를 명시적으로
 * 포함해야 빈이 발견된다. 이를 위해 {@code scanBasePackages}를 상위 공통
 * 패키지 {@code egovframework.springai}로 끌어 올린다.
 *
 * <p>실행 방법:
 * <pre>
 *   ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev      # OpenAI gpt-4o-mini
 *   ./mvnw spring-boot:run -Dspring-boot.run.profiles=airgap   # Ollama qwen3:4b
 * </pre>
 *
 * <p>책임이 가벼운 진입점에 머무는 이유는, 1부·2부의 모든 챕터가 같은 진입점을
 * 재사용하면서 빈만 점진적으로 추가하기 때문이다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@SpringBootApplication(scanBasePackages = "egovframework.springai")
public class EgovMinwonApplication {

    public static void main(String[] args) {
        SpringApplication.run(EgovMinwonApplication.class, args);
    }
}
