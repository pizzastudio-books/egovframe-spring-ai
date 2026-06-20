package egovframework.springai.document.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * 수신 공문의 입력 도메인 모델.
 *
 * <p>수신 부서의 담당 주임이 시스템에 등록하는 공문 1건을 표현한다. eGovFrame
 * 표준 공문 양식에서 LLM 분석에 필요한 필드만 추렸다.
 *
 * <p>실무에서 공문은 한컴 HWP·HWPX·PDF 형식으로 들어온다. 본 책의 6장에서 다룬
 * 한국어 HWP 처리 가이드를 따라 텍스트를 추출한 결과를 {@link #body}에 담는다.
 * 본 챕터에서는 텍스트 추출이 완료되었다고 가정한다.
 *
 * <p>본 도메인은 <strong>읽기 전용 record</strong>다. 분석 흐름은 입력 도메인
 * 자체를 변형하지 않고, 결과 객체 {@link DocumentAnalysis}를 새로 만든다.
 * 이렇게 두면 같은 공문을 여러 차례 재분석해도 입력이 오염되지 않는다.
 *
 * @param documentId      공문 고유 식별자 — 기관 내부 접수 번호
 * @param title           공문 제목(시행문 상단의 제목)
 * @param senderOrg       발송 기관 (예: "행정안전부 정보보호정책과")
 * @param receivedDate    접수일
 * @param effectiveDate   시행일(공문이 효력을 가지는 시점)
 * @param body            본문 텍스트(HWP/PDF에서 추출 완료)
 * @param attachmentNames 붙임 파일 이름 목록(내용은 본 챕터 범위 밖)
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record OfficialDocument(

        @NotBlank(message = "documentId는 필수입니다.")
        String documentId,

        @NotBlank(message = "title은 필수입니다.")
        @Size(max = 300, message = "title은 300자 이내여야 합니다.")
        String title,

        @NotBlank(message = "senderOrg는 필수입니다.")
        String senderOrg,

        @NotNull(message = "receivedDate는 필수입니다.")
        LocalDate receivedDate,

        LocalDate effectiveDate,

        @NotBlank(message = "body는 필수입니다.")
        @Size(max = 30_000, message = "body는 30,000자 이내여야 합니다.")
        String body,

        List<String> attachmentNames
) {

    /**
     * LLM 프롬프트에 부착할 정형 텍스트 표현을 만든다.
     *
     * <p>본 메서드는 도메인 객체가 LLM 입력 형식까지 책임진다 — 일반적인 책임
     * 분리 원칙에 어긋나 보일 수 있다. 그러나 본 서적에서는 "LLM에 보내는 도메인
     * 표현"을 도메인 자체가 알게 해 두는 편이 안전하다고 본다. 이유는:
     * <ul>
     *   <li>필드 추가 시 LLM 프롬프트도 함께 갱신되어야 한다는 사실을 한 곳에서 강제.</li>
     *   <li>여러 호출지점이 같은 형식으로 LLM에 보내도록 자연스럽게 통제.</li>
     * </ul>
     */
    public String toPromptInput() {
        StringBuilder sb = new StringBuilder();
        sb.append("[수신 공문]").append('\n');
        sb.append("문서번호: ").append(documentId).append('\n');
        sb.append("제목: ").append(title).append('\n');
        sb.append("발송기관: ").append(senderOrg).append('\n');
        sb.append("접수일: ").append(receivedDate).append('\n');
        if (effectiveDate != null) {
            sb.append("시행일: ").append(effectiveDate).append('\n');
        }
        if (attachmentNames != null && !attachmentNames.isEmpty()) {
            sb.append("붙임: ").append(String.join(", ", attachmentNames)).append('\n');
        }
        sb.append("\n[본문]\n").append(body);
        return sb.toString();
    }
}
