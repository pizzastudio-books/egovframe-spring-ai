package egovframework.springai.document.service;

/**
 * 공문 분석이 재시도 정책에도 끝내 성공하지 못했을 때 던지는 예외.
 *
 * <p>1부 {@code ClassificationFailedException}과 동일한 의도. LLM 응답이
 * JSON 변환에 실패하거나 Bean Validation을 끝내 통과하지 못한 경우다. 운영 환경에서는
 * 이 예외 발생 시 사람 담당자에게 즉시 알람을 보내는 핸들러를 등록하는 편이 안전.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public class DocumentAnalysisException extends RuntimeException {

    public DocumentAnalysisException(String message) {
        super(message);
    }

    public DocumentAnalysisException(String message, Throwable cause) {
        super(message, cause);
    }
}
