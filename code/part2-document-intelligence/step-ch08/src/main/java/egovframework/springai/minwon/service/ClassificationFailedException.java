package egovframework.springai.minwon.service;

/**
 * LLM 분류 응답이 유효하지 않을 때 발생하는 예외.
 *
 * <p>본 예외는 다음 두 경우에 발생한다:
 * <ol>
 *   <li>{@code BeanOutputConverter}가 응답을 객체로 변환하지 못함 (JSON 파싱 실패)</li>
 *   <li>Bean Validation 검증 실패 — 필수 필드 누락 등</li>
 * </ol>
 *
 * <p>호출 측은 본 예외를 catch해서 사람 검토 큐로 보내는 패턴을 권장한다.
 * "LLM이 모르면 사람에게" 가 본 서적의 일관 원칙이다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public class ClassificationFailedException extends RuntimeException {

    public ClassificationFailedException(String message) {
        super(message);
    }

    public ClassificationFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
