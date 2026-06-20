package egovframework.springai.document.service;

import egovframework.springai.document.domain.DocumentAnalysis;
import egovframework.springai.document.domain.OfficialDocument;
import egovframework.springai.document.domain.ReplyDraft;

/**
 * 분석된 공문 1건에 대해 답신 초안을 생성한다.
 *
 * <p>분석({@link EgovDocumentAnalysisService})과 초안 생성을 인터페이스로 분리한
 * 이유:
 * <ol>
 *   <li>분석은 반드시 한다 — 분류·요약을 보고서·대시보드에 띄워야 함.</li>
 *   <li>초안 생성은 선택이다 — 회신 필수가 아닌 공문은 초안 자체를 만들지 않음.</li>
 *   <li>두 책임을 한 서비스에 둘 경우 분석만 필요한 호출지점도 초안 토큰 비용을
 *       지불하게 된다.</li>
 * </ol>
 *
 * @author egovframe-springai
 * @since 1.0
 */
public interface EgovReplyDraftService {

    /**
     * 답신 초안을 생성한다.
     *
     * <p>analysis의 replyType이 회신 불필요 유형이면 호출자가 사전 차단해야 한다.
     * 본 메서드는 단순화를 위해 replyType과 관계없이 초안을 생성한다 — 컨트롤러가
     * 정책 판단을 담당한다.
     *
     * @param document 답신 대상 공문
     * @param analysis 분석 결과 — 요약·결정사항을 답신 초안 작성에 활용
     * @return 답신 초안
     */
    ReplyDraft draft(OfficialDocument document, DocumentAnalysis analysis);
}
