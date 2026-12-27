package egovframework.springai.environment;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

/** (검증 전용) 전체 Spring 컨텍스트가 실제 기동되는지 — 빈 배선·application.yml 검증. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@EnabledIfEnvironmentVariable(named = "VERIFY_CONTEXT", matches = "true") // 인프라(Redis/pgvector) 필요. 기본 mvn test에서는 건너뜀.
class ApplicationContextVerifyTest {
    @Test
    void contextLoads() {
    }
}
