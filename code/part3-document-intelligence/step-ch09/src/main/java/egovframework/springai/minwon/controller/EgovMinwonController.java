package egovframework.springai.minwon.controller;

import egovframework.springai.minwon.prompt.MinwonPersona;
import egovframework.springai.minwon.service.EgovMinwonService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 5장 행정 민원 응답 REST 컨트롤러.
 *
 * <p>4장 대비 변경: 시민, 민원관 모두 {@code sessionId}를 추가로 받는다.
 * 시민 페르소나에서만 의미가 있으며, 같은 시민이 연속 호출할 때 같은 값을 넘기면
 * 이전 대화를 LLM이 이어서 참고한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/minwon")
@RequiredArgsConstructor
public class EgovMinwonController {

    private final EgovMinwonService egovMinwonService;

    @GetMapping
    public Map<String, Object> askGet(@RequestParam("q") String question,
                                      @RequestParam(value = "persona", defaultValue = "citizen") String personaCode,
                                      @RequestParam(value = "sessionId", required = false) String sessionId,
                                      @RequestParam(value = "channel", required = false) String channel,
                                      @RequestParam(value = "category", required = false) String category) {
        MinwonPersona persona = MinwonPersona.fromCode(personaCode);
        String answer = egovMinwonService.reply(persona, sessionId, question, channel, category);

        return Map.of(
                "persona", persona.code(),
                "sessionId", sessionId == null ? "" : sessionId,
                "question", question,
                "answer", answer
        );
    }

    @PostMapping
    public Map<String, Object> askPost(@Valid @RequestBody MinwonAskRequest request) {
        MinwonPersona persona = MinwonPersona.fromCode(request.persona());
        String answer = egovMinwonService.reply(
                persona,
                request.sessionId(),
                request.question(),
                request.channel(),
                request.category()
        );

        return Map.of(
                "persona", persona.code(),
                "sessionId", request.sessionId() == null ? "" : request.sessionId(),
                "question", request.question(),
                "answer", answer
        );
    }

    public record MinwonAskRequest(
            String persona,
            String sessionId,
            @NotBlank(message = "민원 질문은 비어 있을 수 없습니다.") String question,
            String channel,
            String category
    ) {}
}
