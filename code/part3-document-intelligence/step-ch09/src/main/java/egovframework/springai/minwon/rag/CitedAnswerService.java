package egovframework.springai.minwon.rag;

import egovframework.springai.minwon.advisor.PiiMaskAdvisor;
import egovframework.springai.minwon.config.EgovMinwonProperties;
import egovframework.springai.minwon.prompt.MinwonPersona;
import egovframework.springai.minwon.prompt.MinwonPromptTemplates;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 7장: 시민에게 "근거 인용 의무" 답변을 제공하는 서비스.
 *
 * <p>5장의 {@link egovframework.springai.minwon.service.EgovMinwonServiceImpl}와
 * 책임이 다음과 같이 분리된다.
 * <ul>
 *   <li>5장 서비스: 일상 챗봇 응답. RAG가 있지만 컨텍스트 0개도 답변.</li>
 *   <li>7장 서비스: <strong>근거 인용 의무</strong>. 검색 결과 0개 → 답변 거부.
 *       답변 끝에 항상 [근거] 섹션 자동 부착.</li>
 * </ul>
 *
 * <p>이 장은 시민용으로만 도입한다. 민원관용 회신 초안에도 적용 가능하지만 분량
 * 한계로 이 장에선 시민 한 경로만.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CitedAnswerService {

    @Qualifier("citedChatClient")
    private final ChatClient citedChatClient;
    private final KeywordHybridRetriever retriever;
    private final EgovMetadataFilterBuilder filterBuilder;
    private final MinwonPromptTemplates promptTemplates;
    private final EgovMinwonProperties properties;

    /**
     * 시민 질의에 근거 인용을 강제한 답변을 만든다.
     *
     * @param sessionId 대화 세션 ID. null이면 새 세션.
     * @param question  시민 질의
     * @return 답변 본문 + 근거 출처 목록
     */
    public CitedAnswer reply(String sessionId, String question) {
        if (!StringUtils.hasText(question)) {
            throw new IllegalArgumentException("질문이 비어 있습니다.");
        }

        // 1) 하이브리드 검색: Advisor보다 먼저 실행되므로 질문을 직접 마스킹한다.
        List<Document> hits = retriever.retrieve(
                PiiMaskAdvisor.maskPii(question),
                4,
                filterBuilder.currentlyEffective()
        );

        // 2) 검색 결과 0개 → 답변 거부 ("근거 없으면 답하지 않는다")
        if (hits.isEmpty()) {
            log.info("근거 0개 — 시민에게 답변 거부 응답");
            return new CitedAnswer(
                    properties.getOrgName() + " 안내된 자료에서 해당 내용을 찾지 못했습니다. "
                            + "정확한 안내는 " + properties.getOrgName() + " 민원실(" + properties.getPhone()
                            + ")로 문의해 주세요.",
                    List.of(),
                    "NO_EVIDENCE"
            );
        }

        // 3) 시스템 메시지: "다음 근거만으로 답하라"는 강한 지시
        String today = LocalDate.now().toString();
        String basePersona = promptTemplates.renderSystem(
                MinwonPersona.CITIZEN,
                properties.getOrgName(),
                properties.getPhone(),
                today
        );
        String citedSystem = basePersona + "\n\n" + buildEvidenceSection(hits);

        // 4) ChatClient 호출 (PII, Audit, Memory Advisor 적용)
        String resolvedSessionId = StringUtils.hasText(sessionId)
                ? sessionId
                : UUID.randomUUID().toString();

        String answer = citedChatClient.prompt()
                .system(citedSystem)
                .user(question)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, resolvedSessionId))
                .call()
                .content();

        // 5) 근거 출처 추출
        List<Citation> citations = extractCitations(hits);

        return new CitedAnswer(answer, citations, "OK");
    }

    /**
     * 시스템 메시지에 부착할 근거 섹션을 만든다.
     *
     * <p>형식 예시:
     * <pre>
     * [참고 자료]
     * 1) [○○시 자전거 이용 활성화 조례 제3조 시장의 책무]
     *    제3조(시장의 책무) ...
     * </pre>
     */
    private String buildEvidenceSection(List<Document> hits) {
        StringBuilder sb = new StringBuilder("[참고 자료]\n");
        for (int i = 0; i < hits.size(); i++) {
            Document d = hits.get(i);
            String lawId = String.valueOf(d.getMetadata().getOrDefault("lawId", "자료"));
            String articleNumber = String.valueOf(d.getMetadata().getOrDefault("articleNumber", ""));
            String articleTitle = String.valueOf(d.getMetadata().getOrDefault("articleTitle", ""));

            sb.append(i + 1).append(") [")
                    .append(lawId)
                    .append(StringUtils.hasText(articleNumber) ? " " + articleNumber : "")
                    .append(StringUtils.hasText(articleTitle) ? " " + articleTitle : "")
                    .append("]\n");
            sb.append("   ").append(truncate(d.getText(), 600)).append("\n\n");
        }
        sb.append("\n위 [참고 자료] 외의 정보는 사용하지 마세요. ");
        sb.append("자료에 없는 내용을 물으면 \"안내된 자료에서 해당 내용을 찾지 못했습니다\"라고 답하세요.");
        return sb.toString();
    }

    private List<Citation> extractCitations(List<Document> hits) {
        // 같은 (lawId, articleNumber) 조합은 한 번만 노출
        Set<String> seen = new LinkedHashSet<>();
        List<Citation> citations = new ArrayList<>();
        for (Document d : hits) {
            String lawId = String.valueOf(d.getMetadata().getOrDefault("lawId", "자료"));
            String articleNumber = String.valueOf(d.getMetadata().getOrDefault("articleNumber", ""));
            String articleTitle = String.valueOf(d.getMetadata().getOrDefault("articleTitle", ""));
            String effectiveDate = String.valueOf(d.getMetadata().getOrDefault("effectiveDate", ""));

            String key = lawId + "|" + articleNumber;
            if (seen.add(key)) {
                citations.add(new Citation(lawId, articleNumber, articleTitle, effectiveDate));
            }
        }
        return citations;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    /** 시민에게 노출할 단일 출처. */
    public record Citation(String lawId,
                            String articleNumber,
                            String articleTitle,
                            String effectiveDate) {}

    /**
     * 인용 답변 응답.
     *
     * @param answer    LLM 답변 본문
     * @param citations 근거 목록
     * @param status    "OK" 또는 "NO_EVIDENCE"
     */
    public record CitedAnswer(String answer, List<Citation> citations, String status) {

        /** 인쇄, 로그용 한 줄 요약. */
        public String summary() {
            String cite = citations.stream()
                    .map(c -> "[" + c.lawId() + (StringUtils.hasText(c.articleNumber()) ? " " + c.articleNumber() : "") + "]")
                    .collect(Collectors.joining(", "));
            return "status=" + status + ", citations=" + cite;
        }
    }
}
