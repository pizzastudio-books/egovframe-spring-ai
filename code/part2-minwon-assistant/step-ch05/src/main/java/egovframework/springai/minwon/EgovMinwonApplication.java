package egovframework.springai.minwon;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 3장 첫 행정 민원 챗봇의 진입점.
 *
 * <p>2장의 {@code EgovSpringAiApplication} 대비 본질적인 차이는 없다.
 * 패키지가 {@code environment} → {@code minwon}으로 바뀌었고, 본 챕터부터
 * 1부 5개 챕터에 걸쳐 이 패키지를 공동 도메인으로 확장한다.
 *
 * <p>실행 방법:
 * <pre>
 *   ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev      # OpenAI gpt-4o-mini
 *   ./mvnw spring-boot:run -Dspring-boot.run.profiles=airgap   # Ollama qwen3:4b
 * </pre>
 *
 * <p>책임이 가벼운 진입점에 머무는 이유는, 1부의 모든 챕터가 같은 진입점을
 * 재사용하면서 빈만 점진적으로 추가하기 때문이다. 5장에서 ChatMemory·Advisor가
 * 추가되고, 6장에서 VectorStore, 7장에서 RAG 빈이 모두 이 ApplicationContext 안에서
 * 동작한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@SpringBootApplication
public class EgovMinwonApplication {

    public static void main(String[] args) {
        SpringApplication.run(EgovMinwonApplication.class, args);
    }
}
