package egovframework.springai.minwon;

import egovframework.springai.minwon.prompt.MinwonPersona;
import egovframework.springai.minwon.prompt.MinwonPromptTemplates;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link MinwonPromptTemplates}의 변수 치환을 검증한다.
 *
 * <p>본 테스트는 LLM 호출 없이도 가능한 가장 빠른 검증이다 — PromptTemplate은
 * 순수 문자열 치환이므로 모킹조차 필요 없다. 본 서적은 "프롬프트는 자산"이라는
 * 입장이므로, 프롬프트 변경이 의도치 않게 일어나면 테스트가 실패하도록 두는 것이
 * 좋다.
 */
class MinwonPromptTemplatesTest {

    private final MinwonPromptTemplates templates = new MinwonPromptTemplates();

    @Test
    @DisplayName("시민 시스템 메시지에 기관명 전화 날짜가 치환된다")
    void citizenSystemMessageSubstitutesAgencyPhoneDate() {
        String rendered = templates.renderSystem(
                MinwonPersona.CITIZEN, "○○시청", "02-111-2222", "2026-05-24");

        assertThat(rendered)
                .contains("○○시청")
                .contains("02-111-2222")
                .contains("2026-05-24")
                .contains("어르신")
                .doesNotContain("{orgName}")
                .doesNotContain("{phone}");
    }

    @Test
    @DisplayName("민원관 시스템 메시지에 공무원 지시가 포함된다")
    void officerSystemMessageIncludesOfficerInstructions() {
        String rendered = templates.renderSystem(
                MinwonPersona.OFFICER, "○○시청", "02-111-2222", "2026-05-24");

        assertThat(rendered)
                .contains("○○시청")
                .contains("회신 초안")
                .contains("본 초안은 검토 후 사용해 주십시오");
    }

    @Test
    @DisplayName("사용자 메시지 렌더링은 채널과 카테고리를 포함한다")
    void userMessageRenderingIncludesChannelAndCategory() {
        String rendered = templates.renderUser(
                "주민등록증 재발급 절차", "전화", "주민등록");

        assertThat(rendered)
                .contains("[상담 채널: 전화]")
                .contains("[추정 카테고리: 주민등록]")
                .contains("주민등록증 재발급 절차");
    }

    @Test
    @DisplayName("채널과 카테고리가 null이면 기본값으로 치환된다")
    void nullChannelAndCategoryAreReplacedWithDefaults() {
        String rendered = templates.renderUser("쓰레기 분리수거 문의", null, null);

        assertThat(rendered)
                .contains("[상담 채널: 온라인]")
                .contains("[추정 카테고리: 일반]");
    }
}
