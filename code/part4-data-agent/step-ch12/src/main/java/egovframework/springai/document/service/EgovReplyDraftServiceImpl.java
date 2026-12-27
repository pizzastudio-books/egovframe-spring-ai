package egovframework.springai.document.service;

import egovframework.springai.document.domain.DocumentAnalysis;
import egovframework.springai.document.domain.OfficialDocument;
import egovframework.springai.document.domain.ReplyDraft;
import egovframework.springai.document.prompt.DocumentPromptTemplates;
import egovframework.springai.minwon.advisor.PiiMaskAdvisor;
import egovframework.springai.minwon.config.EgovMinwonProperties;
import egovframework.springai.minwon.rag.EgovMetadataFilterBuilder;
import egovframework.springai.minwon.rag.KeywordHybridRetriever;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * {@link EgovReplyDraftService}의 8장 기본 구현체.
 *
 * <p>이 구현은 2부의 RAG 코어({@link KeywordHybridRetriever},
 * {@link EgovMetadataFilterBuilder})를 그대로 재사용한다. <strong>이것이 이 장의
 * 핵심 메시지다</strong>: 잘 짠 RAG 코어 하나가 다른 업무에서도 그대로 재사용된다.
 *
 * <p>2부 RAG와 다른 점:
 * <ul>
 *   <li>검색 질의가 시민의 질문이 아니라 "공문 제목 + 본문 요약"이다.</li>
 *   <li>{@code QuestionAnswerAdvisor}가 자동 부착하지 않는다. 컨트롤된 시스템
 *       메시지의 {@code {evidence}}에 명시적으로 주입한다.</li>
 *   <li>출처는 시민용 Citation이 아니라 운영자용 ReferencedSource로 노출.</li>
 * </ul>
 *
 * <p>응답 파싱은 단순한 두 줄 형식("제목: ...\n본문: ...")이다. 일관성을 위해
 * JSON 구조화 응답 패턴을 다시 적용할 수도 있지만, 답신 본문은 어차피 자연어
 * 단락이라 추가 구조화 비용 대비 효과가 작다고 보고 이 장은 단순 파서를 쓴다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EgovReplyDraftServiceImpl implements EgovReplyDraftService {

    /** RAG 검색에서 가져올 상위 결과 수. 답신 초안은 시민 답변보다 짧은 컨텍스트로 충분. */
    private static final int RAG_TOP_K = 3;

    @Qualifier("replyDraftChatClient")
    private final ChatClient replyDraftChatClient;

    private final KeywordHybridRetriever retriever;
    private final EgovMetadataFilterBuilder filterBuilder;
    private final DocumentPromptTemplates promptTemplates;
    private final EgovMinwonProperties properties;

    @Override
    public ReplyDraft draft(OfficialDocument document, DocumentAnalysis analysis) {
        if (document == null || analysis == null) {
            throw new IllegalArgumentException("document와 analysis가 모두 필요합니다.");
        }

        // 1) RAG 검색: "공문 제목 + 요약"을 질의로 써서 관련 내부 규정/과거 회신 추출
        String ragQuery = PiiMaskAdvisor.maskPii(document.title() + " " + analysis.summary());
        List<Document> hits = retriever.retrieve(
                ragQuery,
                RAG_TOP_K,
                filterBuilder.currentlyEffective()
        );
        log.debug("답신 초안 RAG — documentId={}, hits={}", document.documentId(), hits.size());

        // 2) evidence 블록 만들기: 시민용 [참고 자료]와 형식은 유사하나 운영용 라벨
        String evidence = buildEvidenceSection(hits);

        // 3) 시스템 메시지 렌더링
        String today = LocalDate.now().toString();
        String systemMessage = promptTemplates.renderReplyDraftSystem(
                properties.getOrgName(),
                today,
                evidence
        );

        // 4) 사용자 메시지: 공문 입력 + 분석 결과 요약
        String userMessage = buildUserMessage(document, analysis);

        // 5) LLM 호출
        String rawResponse = replyDraftChatClient.prompt()
                .system(systemMessage)
                .user(userMessage)
                .call()
                .content();

        // 6) 응답 파싱 ("제목: ...\n본문: ..." 형식)
        ParsedReply parsed = parseResponse(rawResponse);
        List<ReplyDraft.ReferencedSource> sources = extractSources(hits);

        return new ReplyDraft(
                document.documentId(),
                parsed.subject(),
                parsed.body(),
                sources,
                LocalDateTime.now()
        );
    }

    private String buildEvidenceSection(List<Document> hits) {
        if (hits == null || hits.isEmpty()) {
            return "(관련 자료 없음 — 위 5번 규칙에 따라 '[담당자 확인 필요]' 마커 사용)";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < hits.size(); i++) {
            Document d = hits.get(i);
            String lawId = String.valueOf(d.getMetadata().getOrDefault("lawId", "내부 자료"));
            String articleNumber = String.valueOf(d.getMetadata().getOrDefault("articleNumber", ""));

            sb.append(i + 1).append(") [")
                    .append(lawId)
                    .append(StringUtils.hasText(articleNumber) ? " " + articleNumber : "")
                    .append("]\n");
            sb.append("   ").append(truncate(d.getText(), 500)).append("\n\n");
        }
        return sb.toString();
    }

    private String buildUserMessage(OfficialDocument document, DocumentAnalysis analysis) {
        StringBuilder sb = new StringBuilder();
        sb.append("[원 공문]\n").append(document.toPromptInput()).append("\n\n");
        sb.append("[분석 결과 요약]\n");
        sb.append("- 큰 분류: ").append(analysis.category().label()).append('\n');
        sb.append("- 회신 유형: ").append(analysis.replyType().label()).append('\n');
        if (StringUtils.hasText(analysis.replyDueDate())) {
            sb.append("- 회신 시한: ").append(analysis.replyDueDate()).append('\n');
        }
        sb.append("- 요약: ").append(analysis.summary()).append("\n\n");
        sb.append("위 공문에 대한 회신문 초안을 작성하세요.");
        return sb.toString();
    }

    private ParsedReply parseResponse(String raw) {
        if (!StringUtils.hasText(raw)) {
            return new ParsedReply("(제목 없음)", "(본문 없음 — LLM 응답 비어 있음)");
        }
        String text = raw.trim();
        String subject = "(제목 없음)";
        String body = text;

        // "제목: <한 줄>\n본문:\n..." 패턴을 단순 파싱
        int subjectIdx = text.indexOf("제목:");
        int bodyIdx = text.indexOf("본문:");

        if (subjectIdx >= 0 && bodyIdx > subjectIdx) {
            subject = text.substring(subjectIdx + 3, bodyIdx).trim();
            body = text.substring(bodyIdx + 3).trim();
        } else if (subjectIdx >= 0) {
            // "제목:"만 있고 "본문:" 마커가 없으면 전체를 본문으로, 제목은 첫 줄로
            int newlineIdx = text.indexOf('\n', subjectIdx);
            if (newlineIdx > 0) {
                subject = text.substring(subjectIdx + 3, newlineIdx).trim();
                body = text.substring(newlineIdx + 1).trim();
            }
        }
        return new ParsedReply(subject, body);
    }

    private List<ReplyDraft.ReferencedSource> extractSources(List<Document> hits) {
        List<ReplyDraft.ReferencedSource> sources = new ArrayList<>();
        if (hits == null) return sources;
        for (Document d : hits) {
            String sourceId = d.getId();
            String lawId = String.valueOf(d.getMetadata().getOrDefault("lawId", "내부 자료"));
            String articleNumber = String.valueOf(d.getMetadata().getOrDefault("articleNumber", ""));
            String title = lawId + (StringUtils.hasText(articleNumber) ? " " + articleNumber : "");
            sources.add(new ReplyDraft.ReferencedSource(
                    sourceId,
                    title,
                    truncate(d.getText(), 200)
            ));
        }
        return sources;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    private record ParsedReply(String subject, String body) {
    }
}
