package egovframework.springai.environment.service;

/**
 * "Hello, Spring AI" 시연 서비스의 계약.
 *
 * <p>1·2장 도입부에서만 eGovFrame 전통 패턴인 인터페이스 + Impl 분리를 시연한다.
 * 그 이후 챕터는 학습 부담을 줄이기 위해 단일 클래스로 합쳐 작성한다.
 * 이 컨벤션은 {@code code/conventions/code-examples-guide.md}에 정의되어 있다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public interface EgovHelloService {

    /**
     * 주어진 사용자 입력에 대해 LLM 응답 문자열을 동기 호출로 반환한다.
     *
     * <p>본 메서드의 책임은 두 가지뿐이다:
     * <ol>
     *   <li>{@link org.springframework.ai.chat.client.ChatClient} 한 번 호출</li>
     *   <li>응답 본문(text)만 추출해 반환</li>
     * </ol>
     *
     * <p>예외 처리, 재시도, 캐싱 등은 다음 챕터에서 Advisor로 정리한다.
     *
     * @param userMessage 사용자 입력 텍스트. {@code null}이거나 공백이면 안 됨.
     * @return LLM이 생성한 응답 텍스트
     */
    String reply(String userMessage);
}
