package egovframework.springai.document.config;

import egovframework.springai.minwon.advisor.AuditLogAdvisor;
import egovframework.springai.minwon.advisor.PiiMaskAdvisor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 8장 공문서 인텔리전스용 ChatClient 빈 설정.
 *
 * <p>2부 {@code EgovChatClientConfig}와 분리한 이유는 책임 경계를 명확히 두기
 * 위함이다. 시민용 ChatClient(citizenChatClient)와 분석용 ChatClient는 다음과
 * 같이 다른 요구사항을 가진다.
 *
 * <table border="1">
 *   <caption>2부 vs 3부 ChatClient 비교</caption>
 *   <tr><th>구분</th><th>2부 (citizenChatClient)</th><th>3부 (documentAnalysisChatClient)</th></tr>
 *   <tr><td>대상</td><td>시민</td><td>공무원</td></tr>
 *   <tr><td>응답</td><td>자연어 답변</td><td>JSON 구조화</td></tr>
 *   <tr><td>temperature</td><td>0.3 (프로파일 설정)</td><td>0.0 (결정성)</td></tr>
 *   <tr><td>ChatMemory</td><td>필요 (대화)</td><td>불필요 (단발 분석)</td></tr>
 *   <tr><td>RAG</td><td>필수 (시민 답변 근거)</td><td>선택 (답신 초안에만)</td></tr>
 * </table>
 *
 * <p>2부의 advisor({@link PiiMaskAdvisor}, {@link AuditLogAdvisor})는 3부에서도
 * 그대로 재사용한다. 이 장은 분석 자체가 PII를 LLM에 보낼 가능성을 줄이지만
 * (공문 본문에는 시민 정보가 종종 포함됨), 운영상 동일 표준을 적용하는 편이 안전.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Configuration
public class EgovDocumentChatClientConfig {

    /**
     * 공문 분석 전용 ChatClient.
     *
     * <p>분류, 요약, 결정사항 추출은 결정적이어야 한다. 같은 공문을 두 번 분석했을
     * 때 결과가 크게 달라지면 운영팀이 신뢰하지 않는다. 따라서 {@code temperature=0.0}.
     *
     * <p>maxTokens는 의도적으로 두지 않는다. 이 장의 응답은 JSON이라 LLM이
     * 자체적으로 길이를 결정하는 게 자연스럽다. 운영 환경에서 비정상 응답을 막으려면
     * 모델 단의 hard limit(예: OpenAI 4096)을 그대로 신뢰한다.
     */
    @Bean
    @Qualifier("documentAnalysisChatClient")
    public ChatClient documentAnalysisChatClient(ChatClient.Builder builder,
                                                 PiiMaskAdvisor piiMaskAdvisor,
                                                 AuditLogAdvisor auditLogAdvisor) {
        ChatOptions analysisOptions = ChatOptions.builder()
                .temperature(0.0)
                .build();

        return builder
                .defaultOptions(analysisOptions)
                .defaultAdvisors(piiMaskAdvisor, auditLogAdvisor)
                .build();
    }

    /**
     * 답신 초안 생성 전용 ChatClient.
     *
     * <p>답신 초안은 자연어 문장이라 분석보다 조금 더 자유도를 준다(0.2). 다만
     * 격식체 일관성을 잃으면 곤란하므로 0.4 같은 일반 챗봇 값은 쓰지 않는다.
     *
     * <p>RAG Advisor를 여기에 두지 않은 이유: 답신 초안의 RAG는 컨트롤러/서비스
     * 계층에서 명시적으로 검색을 돌리고 그 결과를 시스템 메시지의 {@code {evidence}}에
     * 부착하는 패턴을 쓴다. 자동 Advisor 부착보다 호출 흐름이 명확해서 감사 로그
     * 추적이 쉬워진다.
     */
    @Bean
    @Qualifier("replyDraftChatClient")
    public ChatClient replyDraftChatClient(ChatClient.Builder builder,
                                           PiiMaskAdvisor piiMaskAdvisor,
                                           AuditLogAdvisor auditLogAdvisor) {
        ChatOptions draftOptions = ChatOptions.builder()
                .temperature(0.2)
                .build();

        return builder
                .defaultOptions(draftOptions)
                .defaultAdvisors(piiMaskAdvisor, auditLogAdvisor)
                .build();
    }
}
