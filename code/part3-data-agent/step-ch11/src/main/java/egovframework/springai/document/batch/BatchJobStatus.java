package egovframework.springai.document.batch;

import java.time.LocalDateTime;

/**
 * 배치 작업 1건의 진행 상태 스냅숏.
 *
 * <p>본 record는 Redis Hash에 저장된 진행 상태를 한 시점의 객체로 환원한다.
 * 컨트롤러는 이 객체를 그대로 JSON으로 응답한다 — 운영팀이 새로고침할 때마다
 * 정확한 진행률을 본다.
 *
 * <p>{@code status}는 문자열 상수다. 운영 도구가 라벨을 그대로 표시하기 쉬워서
 * enum 대신 문자열로 두었다. 후속 운영 도구(대시보드)에서 색상·아이콘 매핑은
 * 외부 매핑 테이블로 관리하는 편이 변경에 강하다.
 *
 * @param jobId       배치 작업 고유 ID
 * @param total       총 처리 대상 수
 * @param completed   완료 건수
 * @param failed      실패 건수 (DLQ로 이동된 것 포함)
 * @param status      "RUNNING" | "COMPLETED" | "FAILED" | "CANCELLED"
 * @param startedAt   시작 시각
 * @param finishedAt  종료 시각 (실행 중이면 null)
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record BatchJobStatus(
        String jobId,
        long total,
        long completed,
        long failed,
        String status,
        LocalDateTime startedAt,
        LocalDateTime finishedAt
) {

    /** 진행률(0.0 ~ 1.0). total=0이면 0.0. */
    public double progress() {
        if (total <= 0) return 0.0;
        return (double) (completed + failed) / total;
    }

    /** 사람이 보는 진행률 문자열 — 컨트롤러 응답에 함께 노출. */
    public String progressLabel() {
        return String.format("%.1f%% (%d/%d, failed=%d)",
                progress() * 100.0, completed, total, failed);
    }
}
