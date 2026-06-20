package egovframework.springai.document.governance;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * 평가 보고서의 정확도 계산 검증.
 *
 * <p>본 테스트는 LLM 호출 없이 record의 메서드만 검증한다.
 */
class EvaluationReportTest {

    @Test
    @DisplayName("total이 0이면 정확도는 0이다")
    void accuracyIsZeroWhenTotalIsZero() {
        EvaluationReport r = new EvaluationReport(0, 0, 0, List.of(), LocalDateTime.now());
        assertThat(r.categoryAccuracy()).isEqualTo(0.0);
        assertThat(r.replyTypeAccuracy()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("카테고리 정확도와 회신유형 정확도는 분리 계산된다")
    void categoryAndReplyTypeAccuracyAreComputedSeparately() {
        EvaluationReport r = new EvaluationReport(10, 8, 7, List.of(), LocalDateTime.now());
        assertThat(r.categoryAccuracy()).isCloseTo(0.8, within(0.0001));
        assertThat(r.replyTypeAccuracy()).isCloseTo(0.7, within(0.0001));
    }
}
