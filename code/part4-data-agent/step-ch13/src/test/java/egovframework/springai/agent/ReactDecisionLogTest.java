package egovframework.springai.agent;

import egovframework.springai.agent.react.ReactDecisionLog;
import egovframework.springai.agent.react.ReactStepRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ReAct 의사결정 로그의 누적, 루프 감지, 드레인 동작 검증.
 *
 * <p>실제 LLM 호출 없이 추가/조회만 다룬다.
 */
class ReactDecisionLogTest {

    @Test
    @DisplayName("append은 순번을 자동으로 매긴다")
    void appendAssignsSequenceAutomatically() {
        ReactDecisionLog log = new ReactDecisionLog();
        log.start("corr-1");
        ReactStepRecord r1 = log.append("corr-1", "toolA", "args1", "result1", true, 12L);
        ReactStepRecord r2 = log.append("corr-1", "toolA", "args2", "result2", true, 8L);
        assertThat(r1.stepNumber()).isEqualTo(1);
        assertThat(r2.stepNumber()).isEqualTo(2);
        assertThat(log.currentStepCount("corr-1")).isEqualTo(2);
    }

    @Test
    @DisplayName("같은 도구와 인자가 연속 N회면 루프로 판정된다")
    void sameToolAndArgsRepeatedNTimesIsDetectedAsLoop() {
        ReactDecisionLog log = new ReactDecisionLog();
        log.start("corr-1");
        log.append("corr-1", "getBudgetSummary", "departmentCode=DEPT_IT", "ok", true, 5L);
        log.append("corr-1", "getBudgetSummary", "departmentCode=DEPT_IT", "ok", true, 5L);
        log.append("corr-1", "getBudgetSummary", "departmentCode=DEPT_IT", "ok", true, 5L);
        assertThat(log.isRepeatedAtTail("corr-1", "getBudgetSummary",
                "departmentCode=DEPT_IT", 3)).isTrue();
    }

    @Test
    @DisplayName("도구나 인자가 다르면 루프 판정에서 제외된다")
    void differentToolOrArgsIsNotDetectedAsLoop() {
        ReactDecisionLog log = new ReactDecisionLog();
        log.start("corr-1");
        log.append("corr-1", "getBudgetSummary", "departmentCode=DEPT_IT", "ok", true, 5L);
        log.append("corr-1", "getBudgetSummary", "departmentCode=DEPT_HR", "ok", true, 5L);
        log.append("corr-1", "getBudgetSummary", "departmentCode=DEPT_IT", "ok", true, 5L);
        assertThat(log.isRepeatedAtTail("corr-1", "getBudgetSummary",
                "departmentCode=DEPT_IT", 3)).isFalse();
    }

    @Test
    @DisplayName("finishAndDrain은 트레이스를 반환하고 메모리에서 제거한다")
    void finishAndDrainReturnsTraceAndRemovesFromMemory() {
        ReactDecisionLog log = new ReactDecisionLog();
        log.start("corr-1");
        log.append("corr-1", "toolA", "args1", "r", true, 5L);
        List<ReactStepRecord> drained = log.finishAndDrain("corr-1");
        assertThat(drained).hasSize(1);
        assertThat(log.currentStepCount("corr-1")).isEqualTo(0);
    }
}
