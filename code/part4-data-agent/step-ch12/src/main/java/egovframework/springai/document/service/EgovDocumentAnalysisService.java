package egovframework.springai.document.service;

import egovframework.springai.document.domain.DocumentAnalysis;
import egovframework.springai.document.domain.OfficialDocument;

/**
 * 수신 공문 1건을 LLM으로 분석하여 {@link DocumentAnalysis}를 만든다.
 *
 * <p>본 인터페이스는 2부의 {@code EgovMinwonClassifyService}와 책임이 비슷하지만,
 * 응답의 복잡도가 한 단계 더 높다. 분류, 요약, 결정사항, 회신여부, 담당부서 후보를
 * 동시에 만들기 때문이다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public interface EgovDocumentAnalysisService {

    /**
     * 공문 1건을 분석하여 구조화 결과를 반환한다.
     *
     * @param document 분석 대상 공문
     * @return 분석 결과
     * @throws IllegalArgumentException     입력이 비어 있거나 형식이 맞지 않을 때
     * @throws DocumentAnalysisException    재시도 후에도 응답이 검증을 통과 못한 경우
     */
    DocumentAnalysis analyze(OfficialDocument document);
}
