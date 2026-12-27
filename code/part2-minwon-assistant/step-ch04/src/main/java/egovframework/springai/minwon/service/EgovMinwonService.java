package egovframework.springai.minwon.service;

import egovframework.springai.minwon.prompt.MinwonPersona;

/**
 * 2부 민원 어시스턴트의 핵심 서비스 인터페이스.
 *
 * <p>본 인터페이스는 2부 5개 장(3~7장) 전체에서 살아남는다. 매 장마다
 * 구현체 내부가 바뀌지만, 외부에 보이는 시그니처는 동일하다. 이것이 이 책이
 * "Service 인터페이스 + Impl 분리"를 1, 2장 이후에도 도메인 코어 서비스만 유지하는
 * 이유다. 장별 구현 변화를 인터페이스로 흡수.
 *
 * <p>이 장의 책임 범위:
 * <ul>
 *   <li>입력 검증</li>
 *   <li>페르소나별 시스템 메시지 렌더링</li>
 *   <li>사용자 메시지에 채널, 카테고리 메타 부착</li>
 *   <li>ChatClient 1회 동기 호출</li>
 * </ul>
 *
 * <p>다음 장에서 추가될 책임:
 * <ul>
 *   <li>4장: 구조화 응답 ({@code MinwonResponse} 객체로 매핑)</li>
 *   <li>5장: 대화 기억(ChatMemory), 감사 Advisor, PII 마스킹</li>
 *   <li>6장: RAG 검색 결과 컨텍스트 주입</li>
 *   <li>7장: 하이브리드 검색, 리랭킹, 근거 인용 필수화</li>
 * </ul>
 *
 * @author egovframe-springai
 * @since 1.0
 */
public interface EgovMinwonService {

    /**
     * 시민, 민원관 페르소나에 맞춰 LLM 응답을 생성한다.
     *
     * @param persona  {@link MinwonPersona#CITIZEN} 또는 {@link MinwonPersona#OFFICER}
     * @param question 사용자가 입력한 자연어 질문. 비어 있으면 안 됨.
     * @param channel  상담 채널(예: "전화", "방문", "온라인"). {@code null} 가능.
     * @param category 사전 추정 카테고리(예: "주민등록"). {@code null} 가능.
     * @return LLM이 생성한 응답 텍스트
     */
    String reply(MinwonPersona persona, String question, String channel, String category);
}
