package egovframework.springai.agent.react;

import egovframework.springai.minwon.config.EgovMinwonProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * {@link EgovReactAgentService}의 12장 기본 구현.
 *
 * <p>핵심 흐름:
 * <ol>
 *   <li>요청 시작 시 {@link ReactDecisionLog#start(String)}로 트레이스 컨테이너 준비.</li>
 *   <li>{@link ChatClient}의 자동 도구 호출 흐름을 그대로 사용: Spring AI가 LLM과 도구를
 *       반복 호출한다.</li>
 *   <li>{@link egovframework.springai.agent.tools.ToolInvocationAuditor}가 매 도구 호출 직전
 *       루프/스텝 가드를 체크하고, 한 줄을 트레이스에 추가한다.</li>
 *   <li>가드가 발동하면 {@link ReactLoopAbortException}이 LLM에 흘러 LLM이 응답을 마무리.</li>
 *   <li>요청 종료 시 {@link ReactDecisionLog#finishAndDrain(String)}로 트레이스를 회수.</li>
 * </ol>
 *
 * <p>11장 시스템 메시지에 한 줄을 추가했다. "단계별로 도구를 활용해 답하세요". 이 한 줄이
 * 다중 라운드 호출의 일관성을 끌어올린다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EgovReactAgentServiceImpl implements EgovReactAgentService {

    @Qualifier("agentChatClient")
    private final ChatClient agentChatClient;

    private final ReactDecisionLog decisionLog;
    private final ReactProperties reactProperties;
    private final EgovMinwonProperties properties;

    @Override
    public Result ask(String question) {
        if (!StringUtils.hasText(question)) {
            throw new IllegalArgumentException("질문이 비어 있습니다.");
        }
        String correlationId = MDC.get("correlationId");
        if (correlationId == null) {
            correlationId = UUID.randomUUID().toString();
            MDC.put("correlationId", correlationId);
        }
        decisionLog.start(correlationId);

        boolean aborted = false;
        String answer;
        List<ReactStepRecord> steps;
        try {
            answer = agentChatClient.prompt()
                    .system(buildSystemMessage())
                    .user(question)
                    .call()
                    .content();
        } catch (ReactLoopAbortException loop) {
            // 루프 가드가 LLM 컨텍스트 밖으로 새어 나온 케이스. 보통은 LLM이 잡아 응답하지만,
            // 가드 직후 LLM이 도구를 또 부르려고 시도해서 우리 컨트롤러까지 흐를 수 있다.
            aborted = true;
            log.warn("ReAct 루프 가드 발동 — correlationId={}, message={}",
                     correlationId, loop.getMessage());
            answer = "자동 분석이 안전 한도(" + reactProperties.getMaxSteps()
                    + "스텝)를 초과하여 중단했습니다. 질의를 더 좁혀 다시 시도해 주세요.";
        } finally {
            steps = decisionLog.finishAndDrain(correlationId);
        }

        log.info("ReAct 종료 — correlationId={}, steps={}, aborted={}",
                 correlationId, steps.size(), aborted);
        return new Result(answer, steps, aborted);
    }

    private String buildSystemMessage() {
        return """
                당신은 %s의 행정 업무 보조 에이전트입니다.
                대화 상대는 본 기관의 공무원입니다.

                반드시 지켜야 할 규칙:
                1. 한국어 공문서 격식체 또는 정중한 평서체로 답하세요.
                2. **필요한 정보는 일반 지식으로 답하지 말고 등록된 도구로 직접 조회하세요.**
                3. 복합 질문은 **단계별로 도구를 활용**해 답하세요.
                   예: '집행률이 가장 낮은 부서는?' → listAllBudgetSummaries 호출
                       → 결과를 보고 가장 낮은 부서 확정 → 필요 시 getBudgetSummary로 상세 확인.
                4. 도구 호출이 같은 인자로 반복되거나, 도구 호출이 6회를 초과하면 자동 중단됩니다.
                   이 한도에 가까워지면 결과를 정리해 사용자에게 응답을 마무리하세요.
                5. 도구 호출이 권한 부족으로 실패하면 그 사실을 정확히 안내하세요.
                6. 사실이 불확실하면 추측하지 말고 "확인 후 회신드리겠습니다"라고 답하세요.

                오늘은 %s입니다.
                """.formatted(properties.getOrgName(), LocalDate.now().toString());
    }
}
