package egovframework.springai.minwon.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 2부 민원 어시스턴트 도메인의 정적 메타 정보.
 *
 * <p>실제 공공 SI 프로젝트에서는 이런 메타 정보가 자주 변한다:
 * <ul>
 *   <li>시청, 구청 단위로 기관명 다름</li>
 *   <li>대표 전화, 민원실 위치 변경</li>
 *   <li>2025년 행정구역 개편 → 기관명 통합</li>
 * </ul>
 *
 * <p>코드 안에 하드코딩하지 않고 {@code application.yml}의 {@code egov.minwon.*}
 * 키로 분리해, 운영 단계에서 코드 빌드 없이 값을 갱신할 수 있도록 한다. 이것이
 * eGovFrame 표준 컨벤션이며 이 책 전 장에서 따른다.
 *
 * <p>이 장은 세 필드만 사용한다. 4, 5장에서 카테고리, 담당부서 매핑이 추가된다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
@ConfigurationProperties(prefix = "egov.minwon")
public class EgovMinwonProperties {

    /** 기관명. 시스템 메시지의 {orgName}에 치환된다. */
    private String orgName = "○○시청";

    /** 대표 전화. 시스템 메시지의 {phone}에 치환된다. */
    private String phone = "02-000-0000";

    /**
     * 기본 응대 채널.
     * REST 컨트롤러가 {@code channel} 파라미터를 받지 못한 경우의 폴백.
     */
    private String defaultChannel = "온라인";

    public String getOrgName() {
        return orgName;
    }

    public void setOrgName(String orgName) {
        this.orgName = orgName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getDefaultChannel() {
        return defaultChannel;
    }

    public void setDefaultChannel(String defaultChannel) {
        this.defaultChannel = defaultChannel;
    }
}
