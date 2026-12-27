package egovframework.springai.agent.service;

import egovframework.springai.minwon.config.EgovMinwonProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;

/**
 * {@link EgovAgentService}의 11장 단일 라운드 구현.
 *
 * <p>본 클래스의 핵심은 시스템 메시지 한 줄에 있다 — "필요한 정보는 도구로 직접
 * 조회하라"고 명시한다. 시스템 메시지에 이 한 줄이 빠지면 LLM이 도구를 부르지 않고
 * 일반 지식으로 답하는 사고가 흔하다.
 *
 * <p>본 챕터는 단일 라운드. {@code .call().content()}을 한 번 부르면 LLM이 도구를
 * 0~1회 호출하고 최종 응답을 만든다. 다중 라운드(ReAct)는 12장.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EgovAgentServiceImpl implements EgovAgentService {

    @Qualifier("agentChatClient")
    private final ChatClient agentChatClient;

    private final EgovMinwonProperties properties;

    @Override
    public String ask(String question) {
        if (!StringUtils.hasText(question)) {
            throw new IllegalArgumentException("질문이 비어 있습니다.");
        }
        String systemMessage = buildSystemMessage();
        log.debug("에이전트 호출 — questionLen={}", question.length());

        return agentChatClient.prompt()
                .system(systemMessage)
                .user(question)
                .call()
                .content();
    }

    private String buildSystemMessage() {
        return """
                당신은 %s의 행정 업무 보조 에이전트입니다.
                대화 상대는 본 기관의 공무원입니다.

                반드시 지켜야 할 규칙:
                1. 한국어 공문서 격식체("~함을 알려드립니다") 또는 정중한 평서체로 답하세요.
                2. **필요한 정보는 일반 지식으로 답하지 말고 등록된 도구로 직접 조회하세요.**
                   예: '우리 시 인구는?' → 공공데이터 도구 호출
                       '정보화담당관실 예산 집행률은?' → 예산 도구 호출
                3. 도구 호출이 권한 부족으로 실패하면, 그 사실을 사용자에게 정확히 안내하세요.
                   예: "권한이 부족하여 조회할 수 없습니다. 권한 신청은 인사담당관실로 문의하세요."
                4. 사실관계가 불확실하면 추측하지 말고 "확인 후 회신드리겠습니다"로 응답.
                5. 답변 마지막에 사용한 도구가 있으면 "(근거: <도구 이름>)"을 짧게 표기하세요.

                오늘은 %s입니다.
                """.formatted(properties.getOrgName(), LocalDate.now().toString());
    }
}
