package egovframework.springai.minwon.advisor;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;

import java.time.Instant;
import java.util.UUID;

/**
 * 모든 LLM 호출의 요청·응답·토큰 사용량을 감사 로그로 남긴다.
 *
 * <p>본 Advisor가 남기는 정보:
 * <ul>
 *   <li>호출 ID (UUID) — 한 호출을 추적할 수 있는 단일 키</li>
 *   <li>사용자 ID·세션 ID — 누가, 어느 세션에서 호출했는가</li>
 *   <li>마스킹된 사용자 메시지 — 본 Advisor는 {@link PiiMaskAdvisor} 뒤에 동작해야
 *       원본 PII가 로그에 남지 않는다.</li>
 *   <li>LLM 응답 본문 (truncate)</li>
 *   <li>토큰 사용량 (prompt + completion + total)</li>
 *   <li>호출 시각·소요 시간(ms)</li>
 * </ul>
 *
 * <p>현재 구현은 SLF4J 로거에 한 줄로 남긴다. 운영에서는 Filebeat·Fluentd 등으로
 * 중앙 로그 시스템에 수집하는 것이 일반적이다. 10장에서 감사 로그 표준화를 본격
 * 다룬다.
 *
 * <p>본 Advisor는 {@link PiiMaskAdvisor}보다 큰 ORDER 값을 가진다 — 마스킹이 끝난
 * 뒤에 동작해 원본 PII가 로그에 남지 않게 한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
public class AuditLogAdvisor implements CallAdvisor {

    /** MDC에 traceId를 부착할 때 쓰는 키 이름. */
    public static final String MDC_KEY_AUDIT_ID = "auditId";

    /** PiiMaskAdvisor 뒤에 동작하도록 더 큰 값을 둔다. */
    public static final int ORDER = Integer.MIN_VALUE + 200;

    @Override
    public String getName() {
        return "AuditLogAdvisor";
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        String auditId = UUID.randomUUID().toString();
        Instant startedAt = Instant.now();

        // MDC에 부착 — 본 호출 동안 발생하는 모든 로그가 같은 auditId를 가진다.
        MDC.put(MDC_KEY_AUDIT_ID, auditId);

        String maskedUserText = extractLastUserMessage(request);

        log.info("AUDIT START auditId={} userMessage='{}'",
                 auditId, truncate(maskedUserText, 200));

        try {
            ChatClientResponse response = chain.nextCall(request);

            String answer = extractAnswer(response);
            Usage usage = extractUsage(response);

            long elapsedMs = Instant.now().toEpochMilli() - startedAt.toEpochMilli();

            log.info("AUDIT END auditId={} elapsedMs={} tokensIn={} tokensOut={} tokensTotal={} answer='{}'",
                     auditId,
                     elapsedMs,
                     usage == null ? -1 : usage.getPromptTokens(),
                     usage == null ? -1 : usage.getCompletionTokens(),
                     usage == null ? -1 : usage.getTotalTokens(),
                     truncate(answer, 200));

            return response;
        } catch (RuntimeException e) {
            log.warn("AUDIT FAIL auditId={} error={}", auditId, e.getMessage());
            throw e;
        } finally {
            MDC.remove(MDC_KEY_AUDIT_ID);
        }
    }

    private static String extractLastUserMessage(ChatClientRequest request) {
        if (request == null || request.prompt() == null) {
            return "(empty)";
        }
        return request.prompt().getInstructions().stream()
                .filter(m -> m.getMessageType() == MessageType.USER)
                .map(Message::getText)
                .reduce((first, second) -> second)
                .orElse("(no user message)");
    }

    private static String extractAnswer(ChatClientResponse response) {
        if (response == null || response.chatResponse() == null) {
            return "(no response)";
        }
        ChatResponse chatResponse = response.chatResponse();
        if (chatResponse.getResult() == null || chatResponse.getResult().getOutput() == null) {
            return "(no output)";
        }
        return chatResponse.getResult().getOutput().getText();
    }

    private static Usage extractUsage(ChatClientResponse response) {
        if (response == null || response.chatResponse() == null
                || response.chatResponse().getMetadata() == null) {
            return null;
        }
        return response.chatResponse().getMetadata().getUsage();
    }

    private static String truncate(String s, int max) {
        if (s == null) return "(null)";
        String oneline = s.replace('\n', ' ').replace('\r', ' ');
        return oneline.length() <= max ? oneline : oneline.substring(0, max) + "...";
    }
}
