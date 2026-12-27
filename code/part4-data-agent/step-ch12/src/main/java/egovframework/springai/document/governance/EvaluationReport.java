package egovframework.springai.document.governance;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 평가 실행 결과 보고서.
 *
 * <p>운영자가 보는 화면의 1차 결과물. 카테고리 정확도, 회신유형 정확도, 총 평가 건수,
 * 실행 시각을 한 번에 노출한다.
 *
 * <p>오분류 사례({@link Mismatch})를 함께 담아 둠으로써 평가 직후 운영자가 어떤
 * 패턴이 틀렸는지를 곧바로 본다. 이 정보가 다시 정답셋 보강, 프롬프트 개선의
 * 입력이 된다.
 *
 * @param totalCases          총 평가 건수
 * @param categoryCorrect     카테고리 정답 건수
 * @param replyTypeCorrect    회신유형 정답 건수
 * @param mismatches          오분류 사례 목록(최대 50개)
 * @param executedAt          실행 시각
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record EvaluationReport(
        int totalCases,
        int categoryCorrect,
        int replyTypeCorrect,
        List<Mismatch> mismatches,
        LocalDateTime executedAt
) {

    public double categoryAccuracy() {
        return totalCases == 0 ? 0.0 : (double) categoryCorrect / totalCases;
    }

    public double replyTypeAccuracy() {
        return totalCases == 0 ? 0.0 : (double) replyTypeCorrect / totalCases;
    }

    /** 오분류 1건의 세부 정보. */
    public record Mismatch(
            String documentId,
            String expectedCategory,
            String actualCategory,
            String expectedReplyType,
            String actualReplyType,
            String notes
    ) {
    }
}
