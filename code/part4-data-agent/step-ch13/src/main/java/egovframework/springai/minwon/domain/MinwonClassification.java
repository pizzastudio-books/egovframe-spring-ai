package egovframework.springai.minwon.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * LLM이 분류한 민원의 구조화 응답 객체.
 *
 * <p>4장의 핵심 산출물. {@code StructuredOutputConverter}가 LLM의 JSON 응답을
 * 이 객체로 직렬화한다. 본 클래스의 설계 기준:
 *
 * <ol>
 *   <li>모든 필드는 LLM이 추측 가능해야 한다 — 너무 세부적이면 환각이 늘어난다.</li>
 *   <li>모든 필드는 사람이 검토 가능해야 한다 — 검토 UI에 그대로 노출된다.</li>
 *   <li>도메인 enum을 직접 노출하지 않고 한국어 문자열로 받는다 — LLM이 enum
 *       이름보다 한국어를 훨씬 안정적으로 출력한다. enum 변환은 우리 측에서.</li>
 * </ol>
 *
 * <p>Java record가 아니라 일반 클래스(POJO)인 이유는 Jackson의 {@code @JsonProperty}
 * 명시적 매핑·기본 생성자가 필요하기 때문이다. Spring AI {@code BeanOutputConverter}는
 * 내부적으로 Jackson을 사용한다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class MinwonClassification {

    /**
     * 한 줄 요약. 시민이 작성한 본문에서 핵심을 한 줄로 압축.
     * 너무 길면 운영 검토 UI에서 잘려 보인다.
     */
    @NotBlank(message = "summary는 비어 있을 수 없습니다.")
    @Size(max = 200, message = "summary는 200자 이내로 작성해 주세요.")
    @JsonProperty("summary")
    private String summary;

    /**
     * 카테고리 한국어 라벨. {@link MinwonCategory#fromLabel(String)}로 enum 변환.
     * 예: "주민등록", "복지", "세무".
     */
    @NotBlank(message = "category는 비어 있을 수 없습니다.")
    @JsonProperty("category")
    private String category;

    /**
     * 우선순위 한국어 라벨. {@link Priority#fromLabel(String)}로 enum 변환.
     * 예: "긴급", "높음", "보통", "낮음".
     */
    @NotBlank(message = "priority는 비어 있을 수 없습니다.")
    @JsonProperty("priority")
    private String priority;

    /**
     * 추천 담당 부서 후보 (한국어 라벨). {@link Department#fromLabel(String)}로 변환.
     * 본 챕터는 후보 1~3개를 받는다.
     */
    @NotNull(message = "departmentCandidates는 비어 있을 수 없습니다.")
    @Size(min = 1, max = 3, message = "departmentCandidates는 1~3개여야 합니다.")
    @JsonProperty("departmentCandidates")
    private List<String> departmentCandidates;

    /**
     * LLM이 자신의 분류 신뢰도를 0.0~1.0 사이로 자체 평가한 값.
     * 운영에서는 0.7 미만이면 자동 처리 대신 사람 검토 큐로 보내는 패턴을 권장.
     */
    @JsonProperty("confidence")
    private Double confidence;

    /**
     * LLM이 시민에게 1차로 안내할 자연어 문장.
     * 5장에서 회신 초안 생성으로 본격 확장.
     */
    @JsonProperty("draftReply")
    private String draftReply;

    /** Jackson 직렬화용 기본 생성자. */
    public MinwonClassification() {
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public List<String> getDepartmentCandidates() {
        return departmentCandidates;
    }

    public void setDepartmentCandidates(List<String> departmentCandidates) {
        this.departmentCandidates = departmentCandidates;
    }

    public Double getConfidence() {
        return confidence;
    }

    public void setConfidence(Double confidence) {
        this.confidence = confidence;
    }

    public String getDraftReply() {
        return draftReply;
    }

    public void setDraftReply(String draftReply) {
        this.draftReply = draftReply;
    }

    /** 카테고리 한국어 라벨을 enum으로. */
    public MinwonCategory categoryAsEnum() {
        return MinwonCategory.fromLabel(category);
    }

    /** 우선순위 한국어 라벨을 enum으로. */
    public Priority priorityAsEnum() {
        return Priority.fromLabel(priority);
    }

    /** 부서 후보 한국어 라벨을 enum 리스트로. */
    public List<Department> departmentCandidatesAsEnum() {
        if (departmentCandidates == null || departmentCandidates.isEmpty()) {
            return List.of(Department.defaultFor(categoryAsEnum()));
        }
        return departmentCandidates.stream()
                .map(Department::fromLabel)
                .toList();
    }
}
