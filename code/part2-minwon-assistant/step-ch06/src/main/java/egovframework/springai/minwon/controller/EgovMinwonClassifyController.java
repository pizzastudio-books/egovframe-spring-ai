package egovframework.springai.minwon.controller;

import egovframework.springai.minwon.domain.Department;
import egovframework.springai.minwon.domain.MinwonClassification;
import egovframework.springai.minwon.service.ClassificationFailedException;
import egovframework.springai.minwon.service.EgovMinwonClassifyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 4장 민원 분류 REST 컨트롤러.
 *
 * <p>단일 엔드포인트:
 * <pre>
 *   POST /api/v1/minwon/classify
 *   {
 *     "body": "쓰레기가 며칠째 안 수거되고 있어요. 어디에 연락해야 하나요?"
 *   }
 * </pre>
 *
 * <p>응답:
 * <pre>
 *   {
 *     "raw": { ... 원본 LLM 응답 객체 ... },
 *     "category": "환경위생",
 *     "priority": "보통",
 *     "departmentCandidates": ["환경위생과"],
 *     "departmentCandidatesEnum": ["ENVIRONMENT_HYGIENE"],
 *     "draftReply": "안녕하세요. 쓰레기 수거 지연 ..."
 *   }
 * </pre>
 *
 * <p>응답에 raw 객체와 enum 변환 결과를 함께 노출하는 것은 의도된 결정이다.
 * 운영 단계에서 LLM이 어떻게 한국어 라벨을 출력했는지와 우리가 enum으로 어떻게
 * 매핑했는지를 모두 확인할 수 있어야 분류 품질 개선이 빠르다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/minwon/classify")
@RequiredArgsConstructor
public class EgovMinwonClassifyController {

    private final EgovMinwonClassifyService classifyService;

    @PostMapping
    public Map<String, Object> classify(@Valid @RequestBody ClassifyRequest request) {
        MinwonClassification result = classifyService.classify(request.body());

        // 한국어 라벨을 enum으로 한 번 더 변환해 응답에 함께 노출.
        // 운영 UI에서 enum 그대로의 ordinal 비교가 필요할 수 있다.
        List<String> deptEnums = result.departmentCandidatesAsEnum().stream()
                .map(Department::name)
                .toList();

        return Map.of(
                "raw", result,
                "category", result.getCategory(),
                "categoryEnum", result.categoryAsEnum().name(),
                "priority", result.getPriority(),
                "priorityEnum", result.priorityAsEnum().name(),
                "departmentCandidates", result.getDepartmentCandidates(),
                "departmentCandidatesEnum", deptEnums,
                "draftReply", result.getDraftReply() == null ? "" : result.getDraftReply()
        );
    }

    /**
     * 분류 실패 시 클라이언트가 인지할 수 있도록 422(Unprocessable Entity)를 반환한다.
     *
     * <p>운영에서는 본 응답을 받은 클라이언트가 사람 검토 큐로 자동 전송하는 패턴을
     * 권장한다. "LLM이 모르면 사람에게" 원칙.
     */
    @ExceptionHandler(ClassificationFailedException.class)
    public ResponseEntity<Map<String, Object>> onClassificationFailed(ClassificationFailedException e) {
        log.warn("민원 분류 실패 — message={}", e.getMessage());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(Map.of(
                        "status", "REVIEW_REQUIRED",
                        "reason", e.getMessage()
                ));
    }

    /**
     * 분류 요청 본문.
     *
     * @param body 시민이 작성한 민원 자연어 본문. 필수.
     */
    public record ClassifyRequest(
            @NotBlank(message = "민원 본문은 비어 있을 수 없습니다.") String body
    ) {}
}
