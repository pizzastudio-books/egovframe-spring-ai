package egovframework.springai.environment.controller;

import egovframework.springai.environment.service.EgovHelloService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * "Hello, Spring AI" 검증용 REST 컨트롤러.
 *
 * <p>본 컨트롤러는 두 개의 엔드포인트만 노출한다:
 * <ul>
 *   <li>{@code GET  /api/v1/hello?msg=...} — 쿼리스트링으로 빠른 검증</li>
 *   <li>{@code POST /api/v1/hello} (JSON body) — 실제 사용 패턴</li>
 * </ul>
 *
 * <p>2장 검증 시나리오:
 * <pre>
 *   # 1. 외부망(dev 프로파일) — OPENAI_API_KEY 필요
 *   curl 'http://localhost:8080/api/v1/hello?msg=주민등록증 재발급 절차를 알려주세요'
 *
 *   # 2. 망분리(airgap 프로파일) — Ollama 로컬 11434 필요
 *   curl 'http://localhost:8080/api/v1/hello?msg=주민등록증 재발급 절차를 알려주세요'
 * </pre>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@RestController
@RequestMapping("/api/v1/hello")
@RequiredArgsConstructor
public class EgovHelloController {

    private final EgovHelloService egovHelloService;

    /**
     * GET 방식 검증 엔드포인트. URL에 한국어가 들어가므로 클라이언트가 URL 인코딩을
     * 안전하게 처리해야 한다. 빠른 동작 확인용으로만 사용.
     */
    @GetMapping
    public Map<String, String> helloGet(@RequestParam("msg") String message) {
        String answer = egovHelloService.reply(message);
        return Map.of(
                "question", message,
                "answer", answer
        );
    }

    /**
     * 실제 사용 패턴 — JSON body로 메시지 전송.
     *
     * <p>요청 예시:
     * <pre>
     * {
     *   "message": "주민등록증 재발급 절차를 알려주세요"
     * }
     * </pre>
     */
    @PostMapping
    public Map<String, String> helloPost(@RequestBody HelloRequest request) {
        String answer = egovHelloService.reply(request.message());
        return Map.of(
                "question", request.message(),
                "answer", answer
        );
    }

    /**
     * 요청 본문. Java 17 record로 단순하게 표현.
     * 도메인 객체 컨벤션은 5장에서 본격 정리한다.
     */
    public record HelloRequest(String message) {}
}
