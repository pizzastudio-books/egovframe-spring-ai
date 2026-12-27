package egovframework.springai.agent.controller;

import egovframework.springai.agent.auth.ToolAccessDeniedException;
import egovframework.springai.agent.service.EgovAgentService;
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
 * 11장 행정 에이전트 API 엔드포인트.
 *
 * <p>{@code POST /api/v3/agent/ask} 본 챕터의 유일한 엔드포인트.
 * 질문 1건을 받아 에이전트 응답을 동기로 반환한다.
 *
 * <p>예시 요청:
 * <pre>
 *   curl -X POST http://localhost:8080/api/v3/agent/ask \
 *     -H 'Content-Type: application/json' \
 *     -H 'X-User-Id: gimjuim' \
 *     -H 'X-User-Permissions: PUBLIC_DATA_READ,BUDGET_READ' \
 *     -d '{"question": "정보화담당관실의 올해 예산 집행률은?"}'
 * </pre>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@RestController
@RequestMapping("/api/v3/agent")
@RequiredArgsConstructor
@Validated
public class EgovAgentController {

    private final EgovAgentService agentService;

    @PostMapping("/ask")
    public ResponseEntity<Map<String, Object>> ask(@Valid @RequestBody AskRequest request) {
        String answer = agentService.ask(request.question());
        return ResponseEntity.ok(Map.of(
                "status", "OK",
                "answer", answer
        ));
    }

    /**
     * 권한 거절은 401이 아니라 403으로 응답한다.
     * 본 챕터의 단순 인증(헤더)은 인증 자체는 성공이고, 권한이 부족한 케이스이므로.
     */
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
