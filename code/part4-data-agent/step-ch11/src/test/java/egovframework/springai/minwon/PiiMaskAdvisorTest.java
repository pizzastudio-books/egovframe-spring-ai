package egovframework.springai.minwon;

import egovframework.springai.minwon.advisor.PiiMaskAdvisor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link PiiMaskAdvisor#maskPii(String)}의 정규식 패턴을 검증한다.
 *
 * <p>본 테스트는 LLM 호출 없이 순수 문자열 변환만 본다. 본 Advisor의 진짜 가치는
 * "이 패턴이 정말 마스킹되는가"이므로 입력, 출력을 명시적으로 검증한다.
 */
class PiiMaskAdvisorTest {

    @Test
    @DisplayName("주민등록번호는 뒷자리 첫 자리만 노출한다")
    void residentNumberExposesOnlyFirstDigitOfBackPart() {
        String input = "저는 홍길동 901101-1234567 입니다";
        String output = PiiMaskAdvisor.maskPii(input);

        assertThat(output).contains("901101-1******");
        assertThat(output).doesNotContain("1234567");
    }

    @Test
    @DisplayName("휴대전화번호는 뒤 두 부분이 마스킹된다")
    void mobileNumberMasksLastTwoParts() {
        assertThat(PiiMaskAdvisor.maskPii("연락처는 010-1234-5678 입니다"))
                .contains("010-****-****")
                .doesNotContain("1234")
                .doesNotContain("5678");

        // 010-12345678(하이픈 없음) 케이스
        assertThat(PiiMaskAdvisor.maskPii("010 1234 5678"))
                .contains("010-****-****");
    }

    @Test
    @DisplayName("지역 전화번호도 마스킹된다")
    void landlineNumberIsAlsoMasked() {
        assertThat(PiiMaskAdvisor.maskPii("사무실 02-1234-5678"))
                .contains("02-****-****");
        assertThat(PiiMaskAdvisor.maskPii("문의 031-123-4567"))
                .contains("031-****-****");
    }

    @Test
    @DisplayName("이메일은 로컬 파트 첫 글자만 노출한다")
    void emailExposesOnlyFirstCharOfLocalPart() {
        String input = "이메일은 hong@example.com 입니다";
        String output = PiiMaskAdvisor.maskPii(input);

        assertThat(output).contains("h***@example.com");
        assertThat(output).doesNotContain("hong@");
    }

    @Test
    @DisplayName("한 문장에 여러 PII가 섞여도 모두 마스킹된다")
    void allPiiInSingleSentenceAreMasked() {
        String input = "홍길동(901101-1234567), 010-1234-5678, hong@example.com 입니다";
        String output = PiiMaskAdvisor.maskPii(input);

        assertThat(output)
                .contains("901101-1******")
                .contains("010-****-****")
                .contains("h***@example.com")
                .doesNotContain("1234567")
                .doesNotContain("hong@");
    }

    @Test
    @DisplayName("PII가 없는 문장은 변경되지 않는다")
    void sentenceWithoutPiiIsUnchanged() {
        String input = "동주민센터 위치를 알려 주세요";
        assertThat(PiiMaskAdvisor.maskPii(input)).isEqualTo(input);
    }

    @Test
    @DisplayName("null 입력은 null을 반환한다")
    void nullInputReturnsNull() {
        assertThat(PiiMaskAdvisor.maskPii(null)).isNull();
    }
}
