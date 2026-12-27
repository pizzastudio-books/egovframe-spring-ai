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
 * 3장 행정 민원 응답 REST 컨트롤러.
 *
 * <p>두 개의 엔드포인트:
 * <ul>
 *   <li>{@code GET  /api/v1/minwon?persona=citizen|officer&q=...}</li>
 *   <li>{@code POST /api/v1/minwon} (JSON body)</li>
 * </ul>
 *
 * <p>2장과 비교한 진화:
 * <ul>
 *   <li>2장: 입력 = 단일 문자열 {@code msg}</li>
 *   <li>3장: 입력 = 페르소나, 질문, 채널, 카테고리 4개 필드 객체</li>
 * </ul>
 *
 * <p>이 장에서는 요청, 응답 객체를 Java 17 record로 단순하게 표현한다. 4장에서
 * 응답을 {@code MinwonResponse} 도메인 객체로 강화한다.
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

    /**
     * GET 방식 검증 엔드포인트. URL에 한국어를 넣어야 하므로 빠른 확인용으로만 사용.
     */
    @GetMapping
    public Map<String, Object> askGet(@RequestParam("q") String question,
                                      @RequestParam(value = "persona", defaultValue = "citizen") String personaCode,
                                      @RequestParam(value = "channel", required = false) String channel,
                                      @RequestParam(value = "category", required = false) String category) {
        MinwonPersona persona = MinwonPersona.fromCode(personaCode);
        String answer = egovMinwonService.reply(persona, question, channel, category);

        return Map.of(
                "persona", persona.code(),
                "question", question,
                "answer", answer
        );
    }

    /**
     * 실제 사용 패턴. 요청 본문에 4개 필드를 담는다.
     */
    @PostMapping
    public Map<String, Object> askPost(@Valid @RequestBody MinwonAskRequest request) {
        MinwonPersona persona = MinwonPersona.fromCode(request.persona());
        String answer = egovMinwonService.reply(
                persona,
                request.question(),
                request.channel(),
                request.category()
        );

        return Map.of(
                "persona", persona.code(),
                "question", request.question(),
                "answer", answer
        );
    }

    /**
     * 요청 본문. 도메인 객체는 4장에서 본격 정리하므로 이 장은 record로 충분.
     *
     * @param persona  "citizen" 또는 "officer". 알 수 없으면 시민으로 폴백.
     * @param question 시민, 민원관이 입력한 자연어 질문. 필수.
     * @param channel  상담 채널. 선택.
     * @param category 추정 카테고리. 선택.
     */
    public record MinwonAskRequest(
            String persona,
            @NotBlank(message = "민원 질문은 비어 있을 수 없습니다.") String question,
            String channel,
            String category
    ) {}
}
