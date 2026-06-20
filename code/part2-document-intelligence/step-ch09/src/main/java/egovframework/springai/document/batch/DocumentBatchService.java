package egovframework.springai.document.batch;

import egovframework.springai.document.domain.OfficialDocument;

import java.util.List;

/**
 * 대량 공문에 대한 비동기 배치 분석 진입점.
 *
 * <p>호출자가 즉시 jobId를 받고, 실제 처리는 백그라운드 스레드 풀에서 진행된다.
 * 호출자는 jobId로 진행 상태를 추적한다.
 *
 * <p>본 챕터는 단순 스레드풀 모델을 쓴다. 운영 규모에 따라 Spring Batch
 * (eGovFrame 배치실행환경) 또는 메시지 큐 기반(Spring Cloud Stream)으로
 * 확장할 수 있다 — 본 챕터의 인터페이스를 유지하면 호출자 코드가 바뀌지 않는다.
 *
 * @author egovframe-springai
 * @since 1.0
 */
public interface DocumentBatchService {

    /**
     * 배치 작업을 시작한다. 호출은 즉시 반환된다.
     *
     * @param documents 분석할 공문 목록 (1~10,000건 권장)
     * @return 생성된 jobId
     */
    String submit(List<OfficialDocument> documents);
}
