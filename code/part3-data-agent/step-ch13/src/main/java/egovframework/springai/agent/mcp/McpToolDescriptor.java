package egovframework.springai.agent.mcp;

import java.util.List;

/**
 * MCP 서버가 외부에 노출하는 도구 1건의 메타 정보.
 *
 * <p>본 record의 필드 구성은 MCP(Model Context Protocol) 표준 메시지의
 * {@code tools/list} 응답 스키마를 따른다. 본 챕터는 학습용 간소화된 서버이므로
 * MCP 전체 메시지 포맷을 100% 모사하진 않고, 핵심 필드만 노출한다.
 *
 * @param name        도구 이름 (예: "getBudgetSummary")
 * @param description LLM 설명 (한국어)
 * @param parameters  매개변수 메타 목록
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record McpToolDescriptor(
        String name,
        String description,
        List<Parameter> parameters
) {

    /**
     * 매개변수 1개의 메타.
     *
     * @param name        매개변수 이름
     * @param type        Java 타입 이름(예: "java.lang.String")
     * @param description ToolParam description
     * @param required    필수 여부
     */
    public record Parameter(
            String name,
            String type,
            String description,
            boolean required
    ) {
    }
}
