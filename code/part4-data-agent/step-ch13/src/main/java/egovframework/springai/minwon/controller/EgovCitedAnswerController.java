package egovframework.springai.minwon.controller;

import egovframework.springai.minwon.rag.CitedAnswerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 7장 — 1부 통합 데모용 시민 인용 답변 엔드포인트.
 *
 * <p>3장의 {@code /api/v1/minwon}이 일반 챗봇이라면, 본 컨트롤러의
 * {@code /api/v1/minwon/cited}는 "근거가 있어야만 답한다" 모드다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/minwon/cited")
@RequiredArgsConstructor
public class EgovCitedAnswerController {

    private final CitedAnswerService citedAnswerService;

    @PostMapping
    public CitedAnswerService.CitedAnswer ask(@Valid @RequestBody CitedAskRequest request) {
        CitedAnswerService.CitedAnswer result =
                citedAnswerService.reply(request.sessionId(), request.question());
        log.info("CITED REPLY {}", result.summary());
        return result;
    }

    public record CitedAskRequest(
            String sessionId,
            @NotBlank(message = "질문은 비어 있을 수 없습니다.") String question
    ) {}
}
