package egovframework.springai.minwon.advisor;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 사용자 메시지에 섞여 있는 개인정보(PII)를 LLM에 도달하기 전에 마스킹한다.
 *
 * <p>본 Advisor는 다음 패턴을 마스킹한다.
 * <ul>
 *   <li>주민등록번호 형식: {@code 901101-1234567} → {@code 901101-1*******}</li>
 *   <li>휴대전화 번호: {@code 010-1234-5678} → {@code 010-****-****}</li>
 *   <li>이메일: {@code user@example.com} → {@code u***@example.com}</li>
 *   <li>전화번호(지역): {@code 02-1234-5678} → {@code 02-****-****}</li>
 * </ul>
 *
 * <p>본 Advisor는 의도적으로 "단순 정규식 기반"이다. 진짜 PII 보호는 다음과 같은
 * 다층 방어를 요구한다.
 * <ol>
 *   <li>본 Advisor 같은 1차 필터 (이 챕터)</li>
 *   <li>입력 시점의 동의·고지 (Frontend)</li>
 *   <li>DLP(Data Loss Prevention) 솔루션 연동 (10장 거버넌스)</li>
 *   <li>사후 감사 로그 점검 (10장 거버넌스)</li>
 * </ol>
 *
 * <p>운영에서는 본 Advisor를 끄거나 우회하는 코드 경로가 없는지를 정기적으로
 * 점검해야 한다. 본 챕터의 시민 ChatClient에는 본 Advisor가 첫 번째로 연결된다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public class PiiMaskAdvisor implements CallAdvisor {

    /** 주민등록번호 — 13자리. 뒷자리 첫 자리만 노출. */
    private static final Pattern RRN = Pattern.compile("(\\d{6})-(\\d)(\\d{6})");

    /** 휴대전화 010-XXXX-XXXX 또는 011~019 */
    private static final Pattern MOBILE = Pattern.compile("(01[016789])[-\\s]?(\\d{3,4})[-\\s]?(\\d{4})");

    /** 지역 전화번호 02-XXX-XXXX, 031-XXX-XXXX 등 */
    private static final Pattern LANDLINE = Pattern.compile("(0\\d{1,2})[-\\s](\\d{3,4})[-\\s](\\d{4})");

    /** 이메일 — 단순 패턴 (RFC 완전 준수 아님) */
    private static final Pattern EMAIL = Pattern.compile("([A-Za-z0-9._%+-])[A-Za-z0-9._%+-]*(@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})");

    /**
     * Advisor 실행 순서. 본 Advisor는 가장 먼저 동작해야 한다 — 다른 Advisor가
     * 사용자 메시지를 어딘가에 기록하기 전에 마스킹을 적용해야 한다.
     */
    public static final int ORDER = Integer.MIN_VALUE + 100;

    @Override
    public String getName() {
        return "PiiMaskAdvisor";
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        // 1) 요청의 모든 UserMessage를 마스킹된 사본으로 교체
        Prompt original = request.prompt();
        List<Message> masked = new ArrayList<>();
        for (Message m : original.getInstructions()) {
            if (m instanceof UserMessage um) {
                String maskedText = maskPii(um.getText());
                masked.add(new UserMessage(maskedText));
            } else {
                masked.add(m);
            }
        }

        // 2) 마스킹된 사본을 들고 체인을 진행. 원본 메시지에 닿지 않게 한다.
        ChatClientRequest sanitized = request.mutate()
                .prompt(new Prompt(masked, original.getOptions()))
                .build();

        return chain.nextCall(sanitized);
    }

    /**
     * 본 메서드는 별도 호출 가능하다(테스트 편의). 패키지 private이 아닌 public 이유다.
     */
    public static String maskPii(String text) {
        if (text == null) {
            return null;
        }
        String result = text;
        // 주민번호 — 뒷자리 첫 글자(성별)만 노출
        result = RRN.matcher(result).replaceAll("$1-$2******");
        // 휴대전화 — 번호 중간·끝 모두 마스킹
        result = MOBILE.matcher(result).replaceAll("$1-****-****");
        // 지역 전화 — 번호 중간·끝 모두 마스킹
        result = LANDLINE.matcher(result).replaceAll("$1-****-****");
        // 이메일 — 로컬 파트 첫 글자만 노출
        result = EMAIL.matcher(result).replaceAll("$1***$2");
        return result;
    }
}
