package egovframework.springai.document.governance;

import java.util.Optional;

/**
 * 시맨틱 캐시 — 의미 유사 질의에 대해 과거 응답을 재사용하는 인터페이스.
 *
 * <p>정확 일치 캐시(키 = SHA-256 of prompt)와 다른 점은 "거의 같은 의미"의 질의에도
 * 적중한다는 것이다. 한국어 행정 도메인에서 시민이 같은 질문을 다양한 표현으로
 * 묻는 패턴이 매우 흔하므로 효과가 결정적이다.
 *
 * <p>예시 — 다음 세 질의가 같은 캐시 엔트리에 적중:
 * <ul>
 *   <li>"전입신고 어떻게 하나요?"</li>
 *   <li>"이사하고 주소 어디 바꿔요?"</li>
 *   <li>"전입신고 절차 알려주세요"</li>
 * </ul>
 *
 * <p>본 챕터의 임계값은 0.93이다. 0.95 이상은 거의 정확 일치라 효과가 작고,
 * 0.90 이하는 의미가 다른 응답이 새는 사고가 빈번하다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public interface SemanticCache {

    /**
     * 캐시에서 의미 유사 응답을 조회한다.
     *
     * @param query        조회 질의 텍스트
     * @param namespace    캐시 네임스페이스 — 도메인이 다른 캐시 분리에 활용
     * @return 적중하면 응답 텍스트, 없으면 empty
     */
    Optional<String> lookup(String namespace, String query);

    /** 캐시에 새 엔트리를 적재한다. */
    void store(String namespace, String query, String response);
}
