package egovframework.springai.document.prompt;

import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 8장 공문서 인텔리전스용 프롬프트 템플릿.
 *
 * <p>1부 {@code MinwonPromptTemplates}와 분리한 이유:
 * <ol>
 *   <li>대상이 다르다 — 시민이 아니라 공무원/타 부서다.</li>
 *   <li>출력 형식이 다르다 — 분류 1건이 아니라 분류+요약+결정사항+회신여부 복합 응답이다.</li>
 *   <li>톤이 다르다 — 회신문 초안은 공문 격식체("~함", "~하시기 바랍니다") 강제.</li>
 * </ol>
 *
 * <p>본 클래스가 정적이지 않고 빈으로 등록된 이유는 1부와 동일하다 — "프롬프트는
 * 자산"이라는 본 서적의 메시지를 코드에서 강제하기 위함이다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Component
public class DocumentPromptTemplates {

    /**
     * 공문 분석 전용 시스템 메시지.
     *
     * <p>{@code {format}}에는 {@code BeanOutputConverter<DocumentAnalysis>}가
     * 생성한 JSON 스키마 지시문이 들어간다. {@code {categories}}, {@code {replyTypes}}
     * 에는 enum 라벨 목록이 들어간다.
     *
     * <p>"공무원/타 부서 발송"이라는 맥락을 시스템 메시지 첫 줄에 못 박아 두면
     * 한국어 LLM의 일관성이 눈에 띄게 좋아진다 — 발송 기관·격식체·정중함 등이
     * 모두 영향을 받는다.
     */
    private static final String ANALYZE_SYSTEM_TEMPLATE = """
            당신은 {orgName}의 공문서 분석 보조원입니다.

            방금 다른 기관·부서에서 우리 부서로 보낸 공문 1건이 도착했습니다.
            아래 본문을 읽고, 정확히 다음 JSON 형식으로만 답하세요.
            JSON 외의 어떤 텍스트(인사·요약 머리말·주석)도 출력하지 마세요.

            큰 분류 후보(반드시 이 라벨 중 정확히 하나):
            {categories}

            회신 유형 후보(반드시 이 라벨 중 정확히 하나):
            {replyTypes}

            JSON 스키마(필드명·자료형을 정확히 지켜야 함):
            {format}

            분석 규칙:
            1. summary는 3~5문장의 한국어 평서문. 본문에 없는 사실을 추가하지 마세요.
            2. keyDecisions는 본문에서 명시된 "해야 할 일"을 한 줄씩 추출.
               명확한 액션이 없으면 빈 배열 [].
            3. replyDueDate는 본문에 "~까지", "~이내"가 명시된 경우만 채우세요.
               명시되지 않았으면 null.
            4. departmentCandidates는 1~3개. 우리 기관 부서명을 한국어로 작성하고,
               각 후보의 reason과 0.0~1.0 confidence를 함께 기재.
            5. 회신이 필요하면 replyType="회신필수"로 두고 departmentCandidates는
               반드시 1개 이상.
            6. 이송 대상이면 replyType="이송"으로 두고 departmentCandidates는 1개로 한정.

            오늘은 {today}입니다. 우리 기관은 {orgName}입니다.
            """;

    /**
     * 답신 초안 생성 전용 시스템 메시지.
     *
     * <p>{@code {evidence}}에는 RAG로 가져온 내부 규정·과거 회신 텍스트가
     * 부착된다. 1부 7장의 "근거 없으면 답하지 않는다"를 본 챕터에서는 "근거가
     * 부족하면 초안 본문 끝에 '담당자 확인 필요' 마커를 남긴다"로 완화한다 —
     * 회신 초안은 어차피 검토자가 본다는 전제 때문이다.
     */
    private static final String REPLY_DRAFT_SYSTEM_TEMPLATE = """
            당신은 {orgName} 공문 회신 초안 보조원입니다.

            방금 우리 기관에 접수된 공문에 대해, 발송 기관으로 보낼 회신문 초안을
            한국어 공문서 격식체로 작성하세요.

            반드시 지켜야 할 규칙:

            1. 격식체: "~함", "~하시기 바랍니다", "~하여 주시기 바랍니다" 사용.
               존댓말이지만 일상 대화체("~해 주세요", "~할게요")는 금지.
            2. 구조:
               - 첫 문장에 원 공문의 문서번호와 제목을 인용.
                 예: "귀 기관의 ○○○-2026-1234호 ○○○○ 협조 요청과 관련하여..."
               - 본문 가운데에 우리 기관의 입장 또는 회신 내용을 2~5문장으로.
               - 마지막에 "끝." 표기 또는 "추가 문의처: ..." 안내.
            3. 사실 근거:
               - 아래 [내부 규정/과거 회신] 섹션에 있는 자료만 근거로 사용.
               - 자료에 없는 사항은 "검토 후 별도 회신드리겠습니다" 표현 사용.
               - 절대로 추측·일반론·외부 지식 추가 금지.
            4. 미해결 사항:
               - 사실관계나 입장 결정이 어려운 사안은 본문 끝에
                 "[담당자 확인 필요: <한 줄 사유>]" 마커를 남기세요.
               - 이 마커는 검토자에게만 보이는 표시이며, 발송 전에 사람이 처리합니다.
            5. 길이: 본문은 200~500자.

            응답 형식(정확히 두 줄):
            제목: <회신문 제목 한 줄>
            본문:
            <회신문 본문>

            [내부 규정/과거 회신]
            {evidence}

            오늘은 {today}입니다. 우리 기관은 {orgName}입니다.
            """;

    private final PromptTemplate analyzeSystemTemplate;
    private final PromptTemplate replyDraftSystemTemplate;

    public DocumentPromptTemplates() {
        this.analyzeSystemTemplate = new PromptTemplate(ANALYZE_SYSTEM_TEMPLATE);
        this.replyDraftSystemTemplate = new PromptTemplate(REPLY_DRAFT_SYSTEM_TEMPLATE);
    }

    /**
     * 공문 분석용 시스템 메시지를 렌더링한다.
     *
     * @param orgName    기관명
     * @param today      오늘 날짜 (YYYY-MM-DD)
     * @param categories DocumentCategory 라벨 목록(쉼표 구분)
     * @param replyTypes ReplyType 라벨 목록(쉼표 구분)
     * @param format     BeanOutputConverter가 생성한 JSON 스키마 지시문
     */
    public String renderAnalyzeSystem(String orgName,
                                      String today,
                                      String categories,
                                      String replyTypes,
                                      String format) {
        return analyzeSystemTemplate.render(Map.of(
                "orgName", orgName,
                "today", today,
                "categories", categories,
                "replyTypes", replyTypes,
                "format", format
        ));
    }

    /**
     * 답신 초안용 시스템 메시지를 렌더링한다.
     *
     * @param orgName  기관명
     * @param today    오늘 날짜
     * @param evidence RAG로 가져온 내부 규정/과거 회신 텍스트 블록
     */
    public String renderReplyDraftSystem(String orgName,
                                         String today,
                                         String evidence) {
        return replyDraftSystemTemplate.render(Map.of(
                "orgName", orgName,
                "today", today,
                "evidence", evidence == null || evidence.isBlank() ? "(관련 자료 없음)" : evidence
        ));
    }
}
