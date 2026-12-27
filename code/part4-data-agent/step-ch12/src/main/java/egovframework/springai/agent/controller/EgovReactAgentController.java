package egovframework.springai.agent.controller;

import egovframework.springai.agent.auth.ToolAccessDeniedException;
import egovframework.springai.agent.react.EgovReactAgentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 12장 ReAct 멀티스텝 에이전트 API.
 *
 * <p>11장의 {@code /api/v3/agent/ask}는 그대로 유지(단일 라운드 호환).
 * 이 컨트롤러는 새 엔드포인트 {@code /api/v3/agent/ask-react}를 추가하고
 * 응답에 의사결정 트레이스를 포함한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@RestController
@RequestMapping("/api/v3/agent")
@RequiredArgsConstructor
@Validated
public class EgovReactAgentController {

    private final EgovReactAgentService reactAgent;

    @PostMapping("/ask-react")
    public ResponseEntity<Map<String, Object>> askReact(@Valid @RequestBody AskRequest request) {
        EgovReactAgentService.Result result = reactAgent.ask(request.question());
        return ResponseEntity.ok(Map.of(
                "status", result.aborted() ? "ABORTED" : "OK",
                "answer", result.answer(),
                "steps", result.steps()
        ));
    }

    @ExceptionHandler(ToolAccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessDenied(ToolAccessDeniedException e) {
        log.warn("도구 권한 거절 — {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                "status", "FORBIDDEN",
                "message", e.getMessage()
        ));
    }

    public record AskRequest(@NotBlank(message = "question은 비어 있을 수 없습니다.") String question) {
    }
}
