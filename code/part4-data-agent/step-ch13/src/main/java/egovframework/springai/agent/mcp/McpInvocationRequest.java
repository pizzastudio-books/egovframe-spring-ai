package egovframework.springai.agent.mcp;

import jakarta.validation.constraints.NotBlank;

import java.util.Map;

/**
 * MCP {@code tools/call} 요청 본문.
 *
 * @param name       호출할 도구 이름
 * @param arguments  매개변수 이름 → 값 매핑(JSON 값)
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record McpInvocationRequest(
        @NotBlank(message = "name은 필수입니다.") String name,
        Map<String, Object> arguments
) {
}
