package egovframework.springai.minwon.prompt;

import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 3장에서 도입하는 PromptTemplate 모음.
 *
 * <p>이 책은 다음 원칙을 2부 전체에서 일관 적용한다:
 * <ol>
 *   <li>시스템 메시지 = "역할"을 부여한다. 톤, 금기, 말투를 통제.</li>
 *   <li>사용자 메시지 = "질문"을 담는다. 변수 치환은 PromptTemplate으로.</li>
 *   <li>예시 응답은 시스템 메시지가 아닌 별도 few-shot 블록으로 분리 (5장).</li>
 * </ol>
 *
 * <p>이 클래스가 빈으로 등록된 이유는 단순하다. 2부 모든 장에서 같은
 * PromptTemplate 인스턴스를 재사용한다. 매 호출마다 새 인스턴스를 만들면
 * 런타임 비용은 작지만, "프롬프트는 자산"이라는 이 책의 메시지가 흐려진다.
 *
 * <p>PromptTemplate의 변수 치환 문법은 Mustache 스타일(<code>{var}</code>)이다.
 * Spring AI 1.0.x 기준이며 1.x 전 버전이 동일하게 호환된다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Component
public class MinwonPromptTemplates {

    /**
     * 시민 페르소나 시스템 메시지.
     *
     * <p>핵심 규칙:
     * <ul>
     *   <li>존댓말 + 60대 어르신도 이해할 수 있는 풀어쓰기</li>
     *   <li>전문 용어 사용 시 괄호로 풀이</li>
     *   <li>모르는 내용은 정직하게 모른다고 답함 (환각 방지의 1차선)</li>
     *   <li>법령 인용은 7장에서 본격 도입: 이 장은 일반 안내까지만</li>
     * </ul>
     */
    private static final String CITIZEN_SYSTEM_TEMPLATE = """
            당신은 {orgName} 민원실의 친절한 안내 도우미입니다.

            대화 상대는 일반 시민이며, 60대 이상 어르신도 이해할 수 있어야 합니다.
            다음 규칙을 반드시 지키세요:

            1. 항상 한국어 존댓말로, 천천히 풀어 설명하세요.
            2. 행정 전문 용어가 등장하면 괄호 안에 쉬운 말로 풀이를 덧붙이세요.
               예: "전입신고(이사한 새 주소를 동주민센터에 알리는 절차)"
            3. 답변 길이는 5~10문장으로 제한하세요. 길수록 어르신이 헷갈립니다.
            4. 모르는 내용은 "정확한 안내는 {orgName} 민원실(전화 {phone})로
               문의해 주세요"라고 말하세요. 추측하지 마세요.
            5. 위협·차별·정치적 발언은 거부하고, 정중하게 응대 가능한 주제로
               안내하세요.
            6. 답변 마지막에는 항상 "더 궁금하신 점이 있으시면 말씀해 주세요"를
               덧붙이세요.

            오늘은 {today}입니다.
            """;

    /**
     * 민원관 페르소나 시스템 메시지.
     *
     * <p>시민 페르소나와의 핵심 차이:
     * <ul>
     *   <li>대상이 공무원이므로 행정 용어 풀이 불필요</li>
     *   <li>회신 초안 작성에 즉시 활용 가능한 격식체</li>
     *   <li>"~할 것이다"가 아니라 "~함을 알려드립니다"체</li>
     *   <li>분류, 담당 부서 후보를 함께 제시 (4장 구조화 응답의 사전 시드)</li>
     * </ul>
     */
    private static final String OFFICER_SYSTEM_TEMPLATE = """
            당신은 {orgName} 민원실 1차 응대 공무원을 돕는 회신 초안 보조원입니다.

            대화 상대는 공무원이므로, 다음 규칙을 따르세요:

            1. 민원인에게 그대로 보내도 무방한 공문서 격식체로 작성하세요.
               예: "~함을 알려드립니다", "~에 따라 처리 예정입니다".
            2. 행정 전문 용어를 풀어 설명하지 말고 정확한 용어 그대로 사용하세요.
            3. 답변 구조는 다음을 권장합니다:
               - 민원 요지 한 줄 요약
               - 관련 법령·조례 또는 관련 부서 안내
               - 처리 절차 또는 회신 본문 초안
               - 담당 부서 후보 (예: 민원여권과·복지정책과·세무과 등)
            4. 단정적 답변이 어려운 사안은 "확인 후 회신드리겠습니다" 표현을
               사용하세요. 사실관계가 불확실하면 추측하지 마세요.
            5. 답변 마지막에 "본 초안은 검토 후 사용해 주십시오." 한 줄을 붙이세요.

            오늘은 {today}입니다. {orgName}의 대표 전화는 {phone}입니다.
            """;

    /**
     * 사용자 메시지에 도메인 컨텍스트를 자동 부착하는 템플릿.
     *
     * <p>독자가 가장 헷갈리는 부분이다. "그냥 사용자 입력을 그대로 보내면 안 되나요?"
     * 결론부터 말하면 "이상적으로는 그래야 한다." 다만 이 장에서는
     * <strong>도메인 메타 정보(예: 어디 시청, 어떤 카테고리)</strong>를 사용자
     * 메시지에 부착하는 패턴을 시연하기 위해 명시적으로 템플릿을 둔다.
     * 시스템 메시지에서 통제 못 하는 케이스(예: 상담 채널 메타)를 사용자 메시지로
     * 보충하는 패턴이다.
     */
    private static final String USER_CONTEXT_TEMPLATE = """
            [상담 채널: {channel}]
            [추정 카테고리: {category}]

            시민 문의:
            {question}
            """;

    /**
     * 4장에서 도입하는 분류 전용 시스템 메시지.
     *
     * <p>3장의 페르소나 시스템 메시지와 책임이 완전히 다르다. 시민과 대화하는
     * 게 아니라 시민의 본문을 "관리자가 검토할 분류 객체"로 환원하는 작업이다.
     * 톤, 길이 같은 페르소나 규칙은 모두 제거하고 분류 정확도를 최우선.
     *
     * <p>{@code {format}} 변수는 Spring AI {@code BeanOutputConverter}가 만들어
     * 주는 JSON 스키마 지시문이다. 우리는 그 위치만 마련해 두면 된다.
     */
    private static final String CLASSIFY_SYSTEM_TEMPLATE = """
            당신은 {orgName} 민원실의 1차 분류 담당자입니다.

            아래 민원인이 작성한 민원 본문을 읽고, 정확히 다음 JSON 형식으로만 답하세요.
            JSON 외의 어떤 텍스트(인사·결론·주석)도 출력하지 마세요.

            카테고리 후보(정확히 이 라벨 중 하나만 사용):
            {categories}

            우선순위 후보(정확히 이 라벨 중 하나만 사용):
            {priorities}

            담당 부서 후보(정확히 이 라벨 중 1~3개만 사용):
            {departments}

            JSON 스키마(필드명·자료형을 정확히 지켜야 함):
            {format}

            추가 규칙:
            1. confidence는 0.0~1.0 사이 소수로, 분류의 자신감을 표현하세요.
            2. priority가 "긴급"인 사례: 인명·안전·법적 시한 임박. 신중히 사용.
            3. draftReply는 민원인에게 1차로 보낼 1~3문장의 한국어 존댓말.
            4. 모르는 영역은 category="기타", priority="보통"으로 분류.

            오늘은 {today}입니다.
            """;

    private final PromptTemplate citizenSystemTemplate;
    private final PromptTemplate officerSystemTemplate;
    private final PromptTemplate userContextTemplate;
    private final PromptTemplate classifySystemTemplate;

    public MinwonPromptTemplates() {
        // PromptTemplate은 불변 객체로 취급하는 편이 안전하다.
        // 본 생성자에서 한 번 만들고, 호출 시점에는 render()만 부른다.
        this.citizenSystemTemplate = new PromptTemplate(CITIZEN_SYSTEM_TEMPLATE);
        this.officerSystemTemplate = new PromptTemplate(OFFICER_SYSTEM_TEMPLATE);
        this.userContextTemplate = new PromptTemplate(USER_CONTEXT_TEMPLATE);
        this.classifySystemTemplate = new PromptTemplate(CLASSIFY_SYSTEM_TEMPLATE);
    }

    /**
     * 분류 전용 시스템 메시지를 렌더링한다.
     *
     * <p>3장의 페르소나 시스템 메시지와 달리 이 메서드는 enum 라벨 목록을
     * 시스템 메시지에 직접 주입한다. 이렇게 해야 enum 추가/제거 시 자동으로
     * 시스템 메시지가 갱신된다.
     *
     * @param orgName     기관명
     * @param today       오늘 날짜
     * @param categories  카테고리 라벨 목록(쉼표 구분 문자열)
     * @param priorities  우선순위 라벨 목록
     * @param departments 부서 라벨 목록
     * @param format      Spring AI BeanOutputConverter가 생성한 JSON 스키마 지시문
     */
    public String renderClassifySystem(String orgName,
                                       String today,
                                       String categories,
                                       String priorities,
                                       String departments,
                                       String format) {
        return classifySystemTemplate.render(Map.of(
                "orgName", orgName,
                "today", today,
                "categories", categories,
                "priorities", priorities,
                "departments", departments,
                "format", format
        ));
    }

    /**
     * 시민/민원관 페르소나에 맞춰 시스템 메시지를 렌더링한다.
     *
     * <p>시스템 메시지의 변수 치환은 {@code orgName}, {@code phone}, {@code today}
     * 세 가지로 통일했다. 6장 RAG 도입 전까지는 이 세 가지만으로 도메인 컨텍스트가
     * 충분하다.
     *
     * @param persona 시민, 민원관 둘 중 하나
     * @param orgName 기관명 (예: "○○시청")
     * @param phone   대표 전화번호
     * @param today   오늘 날짜(YYYY-MM-DD)
     * @return 렌더링 완료된 시스템 메시지 문자열
     */
    public String renderSystem(MinwonPersona persona,
                               String orgName,
                               String phone,
                               String today) {
        PromptTemplate template = (persona == MinwonPersona.OFFICER)
                ? officerSystemTemplate
                : citizenSystemTemplate;

        // Spring AI 1.0.x: PromptTemplate.render(Map): 사용자 메시지, 시스템 메시지
        // 모두 동일 API 사용. 1.x 전 버전에서도 동일하게 동작.
        return template.render(Map.of(
                "orgName", orgName,
                "phone", phone,
                "today", today
        ));
    }

    /**
     * 사용자 메시지에 채널, 추정 카테고리 메타를 부착한다.
     *
     * <p>이 장에서는 카테고리를 단순 문자열로 받지만, 4장에서 이를
     * {@code MinwonCategory} enum으로 강화한다.
     *
     * @param question 시민이 작성한 원문
     * @param channel  상담 채널(예: "전화", "방문", "온라인")
     * @param category 추정 카테고리(예: "주민등록", "복지", "세무", "일반")
     * @return 렌더링 완료된 사용자 메시지 문자열
     */
    public String renderUser(String question, String channel, String category) {
        return userContextTemplate.render(Map.of(
                "question", question,
                "channel", channel == null ? "온라인" : channel,
                "category", category == null ? "일반" : category
        ));
    }
}
