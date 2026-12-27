package egovframework.springai.minwon.service;

import egovframework.springai.minwon.domain.MinwonClassification;

/**
 * 4장에서 도입하는 민원 분류 전용 서비스.
 *
 * <p>3장의 {@link EgovMinwonService}와 책임이 분리된다.
 * <ul>
 *   <li>{@link EgovMinwonService}: 시민, 민원관과 대화: 자연어 응답</li>
 *   <li>{@link EgovMinwonClassifyService}: 민원 본문 분류: 구조화 응답</li>
 * </ul>
 *
 * <p>같은 ChatModel을 사용하지만 별도 서비스로 둔다. 분류는 일반적으로
 * 백오피스 자동화 파이프라인에 들어가고, 대화는 시민 접점에 들어간다. 두 채널이
 * 요구하는 SLA, 감사, 테스트가 다르다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public interface EgovMinwonClassifyService {

    /**
     * 시민이 작성한 민원 본문을 읽고 분류 객체를 반환한다.
     *
     * @param body 시민이 작성한 민원 자연어 본문. 비어 있으면 안 됨.
     * @return 분류 결과 객체. {@code null}이 될 수 없다.
     * @throws IllegalArgumentException 본문이 비어 있는 경우
     * @throws ClassificationFailedException 재시도 후에도 응답이 유효하지 않은 경우
     */
    MinwonClassification classify(String body);
}
