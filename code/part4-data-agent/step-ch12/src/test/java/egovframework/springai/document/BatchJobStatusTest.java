package egovframework.springai.document;

import egovframework.springai.document.batch.BatchJobStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * 진행 상태 record의 파생값 검증.
 *
 * <p>이 테스트는 Redis 없이 record의 메서드만 검증한다. Redis 통합 검증은
 * Testcontainers를 쓰는 별도 통합 테스트로 분리하는 것이 자연스럽다 — 본 챕터의
 * 단위 테스트 범위에서는 제외.
 */
class BatchJobStatusTest {

    @Test
    @DisplayName("progress는 total 0이면 0이다")
    void progressIsZeroWhenTotalIsZero() {
        BatchJobStatus s = new BatchJobStatus(
                "job-1", 0L, 0L, 0L, "RUNNING",
                LocalDateTime.now(), null);
        assertThat(s.progress()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("progress는 completed와 failed의 합을 total로 나눈 값이다")
    void progressIsCompletedPlusFailedOverTotal() {
        BatchJobStatus s = new BatchJobStatus(
                "job-1", 10L, 7L, 1L, "RUNNING",
                LocalDateTime.now(), null);
        assertThat(s.progress()).isCloseTo(0.8, within(0.0001));
    }

    @Test
    @DisplayName("progressLabel은 퍼센트와 분자 분모를 포함한다")
    void progressLabelIncludesPercentAndFraction() {
        BatchJobStatus s = new BatchJobStatus(
                "job-1", 100L, 42L, 3L, "RUNNING",
                LocalDateTime.now(), null);
        assertThat(s.progressLabel())
                .contains("45.0%")
                .contains("42/100")
                .contains("failed=3");
    }
}
