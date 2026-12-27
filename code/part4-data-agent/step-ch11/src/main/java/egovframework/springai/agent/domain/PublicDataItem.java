package egovframework.springai.agent.domain;

/**
 * 공공데이터포털 단순화된 데이터 1행.
 *
 * <p>실제 data.go.kr API 응답은 데이터셋마다 스키마가 다르다. 이 장은 학습용
 * 단순 통계 데이터를 가정한다. 실제 운영에서는 API별 응답 DTO를 별도로 만들고,
 * 도구 메서드의 반환 타입을 정확히 매핑한다.
 *
 * @param region    행정구역(시도, 시군구)
 * @param indicator 지표명 (예: "주민등록인구")
 * @param value     수치
 * @param unit      단위 (예: "명")
 * @param yearMonth YYYY-MM
 *
 * @author egovframe-springai
 * @since 1.0
 */
public record PublicDataItem(
        String region,
        String indicator,
        double value,
        String unit,
        String yearMonth
) {
}
