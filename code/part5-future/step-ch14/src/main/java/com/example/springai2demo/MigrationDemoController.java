package com.example.springai2demo;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 1.x → 2.0 마이그레이션 시연 컨트롤러.
 *
 * <p>본 챕터의 핵심 변경 두 가지를 직접 손으로 확인할 수 있다.
 *
 * <h2>1) ChatOptions 빌더 강제</h2>
 *
 * <p>1.x에서는 다음 두 가지 패턴이 모두 가능했다:
 * <pre>
 *   // 1.x — 단축형
 *   chatClient.prompt().options(ChatOptions.builder().temperature(0.0).build())...
 *
 *   // 1.x — 사업자별
 *   chatClient.prompt().options(OpenAiChatOptions.builder().withTemperature(0.0).build())...
 * </pre>
 *
 * <p>2.0에서는 다음 빌더 패턴이 표준으로 강제되며, {@code withXxx} 메서드가 제거되었다:
 * <pre>
 *   // 2.0 — 표준
 *   chatClient.prompt().options(ChatOptions.builder().temperature(0.0).build())...
 * </pre>
 *
 * <h2>2) ChatClient.create(builder)가 deprecated</h2>
 *
 * <p>1.x에서는 {@code ChatClient.create(builder)}와 {@code builder.build()}가 모두 가능.
 * 2.0에서는 후자만 권장. 본 컨트롤러는 후자 패턴을 사용한다.
 *
 * @author egovframe-springai
 * @since 2.0
 */
@RestController
@RequestMapping("/api/v2/migrate")
public class MigrationDemoController {

    private final ChatClient chatClient;

    @Autowired
    public MigrationDemoController(ChatClient.Builder builder) {
        // 2.0: ChatClient.Builder의 build()로 인스턴스 생성
        this.chatClient = builder
                // 2.0 변경: defaultOptions가 ChatOptions가 아니라 ChatOptions.Builder를 받는다.
                // 1.x의 .build() 호출을 제거하고 빌더를 그대로 넘긴다.
                .defaultOptions(ChatOptions.builder()
                        .temperature(0.2))
                .defaultSystem("당신은 한국 공공 행정 어시스턴트입니다. 한국어로 답하세요.")
                .build();
    }

    /**
     * 가장 단순한 1.x → 2.0 호환 호출.
     * 1.x의 `prompt().user(msg).call().content()` 패턴이 2.0에서도 그대로 동작.
     */
    @GetMapping("/hello")
    public Map<String, String> hello(@RequestParam("msg") String message) {
        String answer = chatClient.prompt()
                .user(message)
                .call()
                .content();
        return Map.of(
                "question", message,
                "answer", answer,
                "version", "spring-ai-2.0"
        );
    }
}
