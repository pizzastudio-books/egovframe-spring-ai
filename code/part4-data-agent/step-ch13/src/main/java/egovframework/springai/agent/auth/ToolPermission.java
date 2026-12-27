package egovframework.springai.agent.auth;

/**
 * 도구 호출에 필요한 권한 라벨.
 *
 * <p>실제 운영 환경의 eGovFrame 권한관리 컴포넌트는 훨씬 세밀하다(부서, 역할, 시간대).
 * 이 장은 라벨 5개로 단순화한다. Tool Calling 패턴을 보여주는 게 목적이고,
 * 실제 권한 매핑은 기관별 표준에 따라 다르기 때문이다.
 *
 * <p>각 라벨은 eGovFrame 권한관리의 "권한 코드"와 1:1 매핑된다는 가정으로,
 * 운영 도입 시에는 {@code EgovUserDetails}에서 권한 코드 목록을 꺼내 본 enum과
 * 매칭하는 어댑터를 한 클래스 추가하면 된다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public enum ToolPermission {

    /** 공공데이터포털 등 외부 공개 API 호출. 거의 모든 사용자 허용. */
    PUBLIC_DATA_READ,

    /** 부서 예산 집행률 조회. 부서장, 예산 담당자만. */
    BUDGET_READ,

    /** 인사 정보 조회. 인사담당관실만. */
    HR_READ,

    /** 복무(출퇴근, 휴가) 조회. 본인 + 부서장. */
    ATTENDANCE_READ,

    /** 정책 영향 분석 등 내부 통계. 정책기획관, 기관장 보좌. */
    POLICY_ANALYTICS_READ
}
