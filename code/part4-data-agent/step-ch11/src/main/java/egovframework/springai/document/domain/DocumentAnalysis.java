package egovframework.springai.document.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 수신 공문 1건에 대한 LLM 분석 결과.
 *
 * <p>본 도메인은 4장 {@code MinwonClassification}보다 한 단계 복잡한 구조화
 * 응답의 표준 예시다. 차이점:
 * <ul>
 *   <li>분류 + 요약 + 결정사항(리스트) + 회신여부 + 담당부서 후보(리스트)를 한 응답에 담음</li>
 *   <li>리스트 필드 2개를 포함: Spring AI의 {@code BeanOutputConverter}가
 *       List 매개타입을 어떻게 처리하는지 확인할 수 있다.</li>
 *   <li>중첩 record({@link DecisionItem}, {@link DepartmentCandidate})를 검증 대상으로 포함.
 *       {@link Valid} 어노테이션이 중첩 객체의 검증을 트리거한다.</li>
 * </ul>
 *
 * <p>필드 순서가 의도적이다. LLM이 JSON을 생성할 때 앞쪽 필드에 더 많은 컨텍스트를
 * 할당하는 경향이 있다. 따라서 가장 중요한 분류, 요약을 앞에 두고, 부수적인
 * 신뢰도, 태그를 뒤에 둔다.
 *
 * @param category           공문 큰 분류
 * @param summary            본문 요약 (3~5문장)
 * @param keyDecisions       본문에서 추출한 결정사항/액션 아이템 목록
 * @param replyType          회신 유형
 * @param replyDueDate       회신 시한 (replyType이 REPLY_REQUIRED인 경우만)
 * @param departmentCandidates 담당 부서 후보 1~3개
 * @param confidence         전체 분석에 대한 신뢰도 (0.0~1.0)
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record DocumentAnalysis(

        @NotNull(message = "category는 필수입니다.")
        DocumentCategory category,

        @NotBlank(message = "summary는 필수입니다.")
        @Size(max = 1500, message = "summary는 1,500자 이내여야 합니다.")
        String summary,

        @NotNull(message = "keyDecisions는 null일 수 없습니다.")
        @Valid
        List<DecisionItem> keyDecisions,

        @NotNull(message = "replyType은 필수입니다.")
        ReplyType replyType,

        /**
         * replyType이 REPLY_REQUIRED일 때만 의미를 가진다. ISO 날짜(YYYY-MM-DD).
         * 본문에 시한이 명시되지 않았는데 회신이 필요하다고 판단된 경우 null로 두고
         * 컨트롤러에서 별도 워크플로(사람이 시한 결정)로 처리한다.
         */
        String replyDueDate,

        @NotEmpty(message = "departmentCandidates는 최소 1개 이상이어야 합니다.")
        @Size(max = 3, message = "departmentCandidates는 최대 3개입니다.")
        @Valid
        List<DepartmentCandidate> departmentCandidates,

        double confidence
) {

    /**
     * 응답 자체에서 빠르게 검증할 수 있는 일관성 규칙.
     *
     * <p>Bean Validation으로 표현하기 까다로운 "필드 간 의존성"을 여기에 모은다.
     * 이 메서드가 false를 반환하면 서비스 계층이 재시도해야 한다.
     *
     * <p>{@link JsonIgnore}가 없으면 JSON에 {@code internallyConsistent} 필드가 추가되어
     * 캐시에 저장한 결과를 다시 읽을 때 역직렬화에 실패한다.
     */
    @JsonIgnore
    public boolean isInternallyConsistent() {
        // 회신 필수인데 후보 부서가 비어 있으면 비정상
        if (replyType == ReplyType.REPLY_REQUIRED && (departmentCandidates == null || departmentCandidates.isEmpty())) {
            return false;
        }
        // 이송 유형인데 후보 부서가 1개를 넘어가면 모순 (이송은 단일 부서로)
        if (replyType == ReplyType.FORWARD && departmentCandidates != null && departmentCandidates.size() > 1) {
            return false;
        }
        return true;
    }
}
