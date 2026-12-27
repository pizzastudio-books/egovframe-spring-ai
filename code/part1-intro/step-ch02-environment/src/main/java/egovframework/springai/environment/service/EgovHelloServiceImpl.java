package egovframework.springai.environment.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * {@link EgovHelloService} 구현체. 가장 단순한 Spring AI 호출의 모범 예.
 *
 * <p>본 클래스는 두 가지를 의도적으로 단순하게 둔다:
 * <ul>
 *   <li>{@code ChatClient}만 의존한다 — Advisor·Memory·Tool 모두 없음</li>
 *   <li>응답을 동기로 받는다 — 스트리밍은 9장에서 본격 다룸</li>
 * </ul>
 *
 * <p>운영 환경에서는 다음을 추가해야 한다(다음 챕터부터 점진 도입):
 * <ul>
 *   <li>5장: 감사 로그 Advisor</li>
 *   <li>5장: PII 마스킹 Advisor</li>
 *   <li>10장: 토큰 비용 모니터링</li>
 *   <li>10장: Semantic Cache</li>
 * </ul>
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Service("egovHelloService")
@RequiredArgsConstructor
public class EgovHelloServiceImpl implements EgovHelloService {

    private final ChatClient chatClient;

    @Override
    public String reply(String userMessage) {
        // 입력 검증 — Spring AI는 빈 프롬프트에 대해 모델 제공사 에러를 그대로 전달하므로
        // 우리 레이어에서 사전 검증하는 것이 사용자 경험에 좋다.
        if (!StringUtils.hasText(userMessage)) {
            throw new IllegalArgumentException("사용자 메시지가 비어 있습니다.");
        }

        log.debug("LLM 호출 시작 — userMessage 길이={}", userMessage.length());

        // ChatClient의 fluent API:
        //   prompt() → user() → call() → content()
        //   각 단계에서 시스템 메시지·옵션·Advisor 추가 가능 (다음 챕터에서 활용)
        String responseText = chatClient.prompt()
                .user(userMessage)
                .call()
                .content();

        log.debug("LLM 응답 수신 — responseText 길이={}",
                  responseText == null ? 0 : responseText.length());

        return responseText;
    }
}
