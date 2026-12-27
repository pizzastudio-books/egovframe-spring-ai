package egovframework.springai.agent.mcp;

import egovframework.springai.agent.auth.ToolAccessDeniedException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * MCP 서버 컨트롤러: 학습용 간소화 구현.
 *
 * <p>엔드포인트:
 * <ul>
 *   <li>{@code GET  /mcp/tools/list}: 도구 디스크립터 목록 반환</li>
 *   <li>{@code POST /mcp/tools/call}: 도구 1개 호출</li>
 * </ul>
 *
 * <p>이 컨트롤러는 MCP 표준 메시지 일부만 지원하는 학습 데모다. 실제 운영에서는
 * Spring AI 공식 MCP 스타터({@code spring-ai-starter-mcp-server-webmvc})를 쓴다.
 * 공식 스타터는 STDIO/SSE/WebFlux 전송 방식을 모두 지원하고, MCP 표준의 모든
 * 메시지 타입을 정확히 처리한다.
 *
 * <p>이 장의 학습 목표는 다음 세 가지를 명확히 보이는 것:
 * <ol>
 *   <li>도구를 외부에 표준 포맷으로 노출하는 흐름</li>
 *   <li>도구 호출 시 11, 12장의 권한, 감사, 루프 가드가 그대로 작동함</li>
 *   <li>인증, 권한이 MCP 진입점에서도 강제됨</li>
 * </ol>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@RestController
@RequestMapping("/mcp")
@RequiredArgsConstructor
public class McpServerController {

    private final McpToolRegistry registry;

    /**
     * 디스크립터 목록 조회. 클라이언트(LLM 호스트, 다른 부서 시스템)가 본 엔드포인트를
     * 첫 호출해 사용 가능 도구를 발견한다.
     */
    @GetMapping("/tools/list")
    public ResponseEntity<Map<String, Object>> listTools() {
        return ResponseEntity.ok(Map.of(
                "tools", registry.list(),
                "count", registry.list().size()
        ));
    }

    /**
     * 도구 호출. 매개변수는 JSON 객체로 전달.
     *
     * <p>11, 12장의 권한, 감사, 루프 가드는 도구 메서드 안의
     * {@link egovframework.springai.agent.tools.ToolInvocationAuditor}에 의해 자동 작동한다.
     * MCP 진입점은 그저 메서드 호출만 하면 된다.
     */
    @PostMapping("/tools/call")
    public ResponseEntity<McpInvocationResult> callTool(@Valid @RequestBody McpInvocationRequest request) {
        McpToolRegistry.ToolBinding binding = registry.find(request.name());
        if (binding == null) {
            return ResponseEntity.badRequest().body(McpInvocationResult.failure(
                    request.name(), "알 수 없는 도구 이름: " + request.name()));
        }
        try {
            Object[] args = bindArguments(binding.method(),
                    request.arguments() == null ? Map.of() : request.arguments());
            Object result = binding.method().invoke(binding.bean(), args);
            return ResponseEntity.ok(McpInvocationResult.ok(request.name(), result));
        } catch (InvocationTargetException ite) {
            Throwable cause = ite.getCause() != null ? ite.getCause() : ite;
            if (cause instanceof ToolAccessDeniedException) {
                throw (ToolAccessDeniedException) cause;
            }
            log.warn("MCP 도구 실행 실패 — name={}, cause={}", request.name(), cause.getMessage());
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(
                    McpInvocationResult.failure(request.name(),
                            cause.getClass().getSimpleName() + ": " + cause.getMessage()));
        } catch (IllegalAccessException iae) {
            log.error("MCP 도구 접근 실패 — name={}", request.name(), iae);
            return ResponseEntity.internalServerError().body(
                    McpInvocationResult.failure(request.name(),
                            "도구 메서드 접근 실패: " + iae.getMessage()));
        }
    }

    @ExceptionHandler(ToolAccessDeniedException.class)
    public ResponseEntity<McpInvocationResult> handleAccessDenied(ToolAccessDeniedException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                McpInvocationResult.failure("(unknown)", e.getMessage()));
    }

    /**
     * 요청 JSON의 매개변수 맵을 메서드 시그니처에 맞춰 변환한다.
     *
     * <p>이 장은 String 단일 타입에 최적화된 단순 변환을 쓴다. 운영용으로는
     * Jackson의 ObjectMapper로 풀 컨버전을 권장한다.
     */
    private Object[] bindArguments(Method method, Map<String, Object> argsMap) {
        Parameter[] params = method.getParameters();
        Object[] values = new Object[params.length];
        for (int i = 0; i < params.length; i++) {
            Object raw = argsMap.get(params[i].getName());
            if (raw == null && params[i].getType().isPrimitive()) {
                throw new IllegalArgumentException(
                        "필수 매개변수 누락: " + params[i].getName());
            }
            values[i] = raw == null ? null : convert(raw, params[i].getType());
        }
        return values;
    }

    private Object convert(Object raw, Class<?> target) {
        if (target.isInstance(raw)) return raw;
        if (target == String.class) return String.valueOf(raw);
        // 이 장은 도구 매개변수가 모두 String이라 추가 변환 불필요.
        // 운영 도입 시 Jackson 컨버터 추가.
        return raw;
    }

    /** {@code /mcp/health}는 다른 부서 시스템의 헬스 체크용. */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");
        body.put("tools", registry.list().size());
        body.put("protocol", "mcp-v1-simplified");
        return ResponseEntity.ok(body);
    }
}
