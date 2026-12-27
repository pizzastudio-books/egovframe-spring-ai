package egovframework.springai.document.controller;

import egovframework.springai.document.domain.OfficialDocument;
import egovframework.springai.document.prompt.DocumentPromptTemplates;
import egovframework.springai.minwon.config.EgovMinwonProperties;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 9장 — SSE 스트리밍으로 분석 진행 상황을 부분 전송하는 컨트롤러.
 *
 * <p>8장의 동기 분석은 대용량 공문 1건에서 5~15초 정도 사용자가 빈 화면을 본다.
 * SSE 스트리밍을 도입하면 LLM이 첫 토큰을 만드는 즉시 부분 응답이 클라이언트로
 * 흐른다. 운영상 체감 지연을 크게 줄인다.
 *
 * <p>구현 전략:
 * <ol>
 *   <li>Spring AI 1.0.x의 {@code .stream().content()}가 {@code Flux<String>}을 반환.</li>
 *   <li>Spring MVC의 {@link SseEmitter}로 변환하여 chunked 응답으로 흘려보낸다.</li>
 *   <li>스트리밍 본문은 LLM 원본 그대로 — 본 챕터는 구조화 JSON이 아닌
 *       <strong>요약 + 답신 초안 단문</strong>을 스트리밍한다.</li>
 * </ol>
 *
 * <p>구조화 응답(JSON)을 스트리밍하지 않는 이유: LLM이 토큰 단위로 출력하는 JSON은
 * 중간 단계에서 깨진 JSON이라 파싱이 불가능하다. 클라이언트가 토큰 누적을 자체 처리해야
 * 하므로 본 챕터의 단순 SSE 데모로는 부적합. 운영에선 결정사항 분류는 동기 호출로,
 * 자연어 요약·답신만 SSE로 흘리는 패턴이 안전하다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@RestController
@RequestMapping("/api/v2/documents")
@RequiredArgsConstructor
public class EgovDocumentStreamController {

    /** SSE 연결 타임아웃 (5분). 대용량 공문의 LLM 응답 지연 여유. */
    private static final long EMITTER_TIMEOUT_MS = 5 * 60 * 1000L;

    @Qualifier("replyDraftChatClient")
    private final ChatClient replyDraftChatClient;

    private final DocumentPromptTemplates promptTemplates;
    private final EgovMinwonProperties properties;

    /**
     * 공문 요약/회신 초안을 SSE로 스트리밍한다.
     *
     * <p>응답 SSE 이벤트:
     * <ul>
     *   <li>{@code event: token}, {@code data: <부분 토큰 문자열>} — LLM 출력의 매 청크</li>
     *   <li>{@code event: done},  {@code data: <누적 글자수>} — 정상 종료</li>
     *   <li>{@code event: error}, {@code data: <오류 메시지>} — 오류 종료</li>
     * </ul>
     *
     * <p>{@link MediaType#TEXT_EVENT_STREAM_VALUE}를 명시해야 일부 프록시(L7)가
     * 응답을 버퍼링하지 않고 흘려보낸다.
     */
    @PostMapping(value = "/draft-reply/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamDraftReply(@Valid @RequestBody OfficialDocument document) {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);

        // 시스템 메시지는 RAG 없이 간소화한 것 — 본 챕터의 SSE 데모 목적이라
        // 검색 단계는 제외. 운영에선 8장의 EgovReplyDraftService 흐름을 그대로
        // 호출하면서 마지막 LLM 단계만 stream()으로 바꾼다.
        String systemMessage = promptTemplates.renderReplyDraftSystem(
                properties.getOrgName(),
                LocalDate.now().toString(),
                "(스트리밍 데모 — RAG 자료 부착 생략)"
        );
        String userMessage = document.toPromptInput() + "\n\n위 공문 요약과 회신 초안을 작성하세요.";

        Flux<String> tokens = replyDraftChatClient.prompt()
                .system(systemMessage)
                .user(userMessage)
                .stream()
                .content();

        AtomicLong charCount = new AtomicLong();
        tokens.subscribe(
                chunk -> {
                    try {
                        if (chunk != null && !chunk.isEmpty()) {
                            emitter.send(SseEmitter.event()
                                    .name("token")
                                    .data(chunk, MediaType.TEXT_PLAIN));
                            charCount.addAndGet(chunk.length());
                        }
                    } catch (IOException e) {
                        log.warn("SSE 전송 중단 — documentId={}, error={}",
                                 document.documentId(), e.getMessage());
                        emitter.completeWithError(e);
                    }
                },
                error -> {
                    log.warn("SSE 스트림 오류 — documentId={}", document.documentId(), error);
                    safeSend(emitter, "error", error.getMessage());
                    emitter.completeWithError(error);
                },
                () -> {
                    safeSend(emitter, "done", String.valueOf(charCount.get()));
                    emitter.complete();
                    log.info("SSE 스트림 완료 — documentId={}, chars={}",
                             document.documentId(), charCount.get());
                }
        );

        return emitter;
    }

    private static void safeSend(SseEmitter emitter, String name, String data) {
        try {
            emitter.send(SseEmitter.event()
                    .name(name)
                    .data(data == null ? "" : data, MediaType.TEXT_PLAIN));
        } catch (IOException ignored) {
            // 이미 닫힌 SSE에 보내는 경우 — 무시한다.
        }
    }
}
