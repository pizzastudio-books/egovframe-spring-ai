package egovframework.springai.agent.mcp;

/**
 * MCP {@code tools/call} 응답.
 *
 * <p>본 챕터는 MCP 표준의 컨텐츠 블록 구조(text/image/resource)를 단순화해
 * {@code result}와 {@code error}로만 노출한다. 학습 목적의 최소 호환 응답.
 *
 * @param name      호출된 도구 이름
 * @param result    성공 시 도구 반환값(JSON 직렬화 대상)
 * @param error     실패 시 에러 메시지
 * @param success   성공 여부
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record McpInvocationResult(
        String name,
        Object result,
        String error,
        boolean success
) {

    public static McpInvocationResult ok(String name, Object result) {
        return new McpInvocationResult(name, result, null, true);
    }

    public static McpInvocationResult failure(String name, String error) {
        return new McpInvocationResult(name, null, error, false);
    }
}
