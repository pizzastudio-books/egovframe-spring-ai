# 챕터 9 — 스트리밍과 배치 처리

## 이 단계에서 할 수 있는 것

- **SSE 스트리밍**으로 답신 초안의 토큰 부분 응답을 실시간 전달한다.
- 대량 공문(최대 10,000건)을 **비동기 배치**로 즉시 제출하고 jobId로 진행 상태를 추적한다.
- 진행 상태는 Redis Hash, 실패 공문은 Redis List(DLQ)에 격리되어 7일간 보관된다.
- 실패 공문 사유를 운영 콘솔에서 패턴 분석할 수 있다.

## 사전 조건

| 항목 | 요구 사항 |
|------|-----------|
| Docker | Redis Stack + pgvector + Ollama (1부 7장과 동일) |
| Java | 17 LTS |
| 적재된 자료 | (선택) 답신 초안 RAG를 쓰지 않는 SSE 데모는 비어 있어도 동작 |

## 실행 방법

```bash
docker compose up -d
cp .env.example .env
export OPENAI_API_KEY=sk-...
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

### SSE 스트리밍 호출

```bash
curl -N -X POST http://localhost:8080/api/v2/documents/draft-reply/stream \
  -H 'Content-Type: application/json' \
  -H 'Accept: text/event-stream' \
  -d @src/main/resources/data/sample-documents/sample-001-budget.json
```

응답 예시(SSE):

```
event: token
data: 귀

event: token
data:  기관의 행정안전부

event: token
data:  정보화기획과-2026-

...

event: done
data: 423
```

### 배치 시작

```bash
curl -X POST http://localhost:8080/api/v2/documents/batch \
  -H 'Content-Type: application/json' \
  -d '{"documents": [<공문 1>, <공문 2>, ...]}'
```

응답:

```json
{
  "jobId": "0fbb1d68-...-...",
  "total": 3,
  "statusUrl": "/api/v2/documents/batch/0fbb1d68-...-..."
}
```

### 진행 상태 조회

```bash
curl http://localhost:8080/api/v2/documents/batch/{jobId}
```

응답:

```json
{
  "jobId": "...",
  "status": "RUNNING",
  "total": 3,
  "completed": 2,
  "failed": 0,
  "progress": "66.7% (2/3, failed=0)",
  "startedAt": "2026-05-25T01:00:00",
  "finishedAt": null,
  "deadLetterCount": 0
}
```

### DLQ 조회

```bash
curl 'http://localhost:8080/api/v2/documents/batch/{jobId}/dead-letters?limit=20'
```

테스트:

```bash
./mvnw test
```

## 이전 단계와의 차이 (vs step-ch08)

| 항목 | 8장 | 9장 |
|------|------|------|
| 응답 방식 | 동기 ResponseEntity | + SSE 스트리밍 |
| 처리량 | 1건 동기 | + 1~10,000건 비동기 배치 |
| 상태 추적 | 응답 1회로 끝 | Redis Hash로 jobId 추적 |
| 실패 격리 | 분석 예외 → 호출자에게 즉시 | + DLQ(Redis List) 7일 보관 |
| 새 패키지 | — | `egovframework.springai.document.batch.*` |
| 새 엔드포인트 | — | `/draft-reply/stream`, `/batch`, `/batch/{id}`, `/batch/{id}/dead-letters` |

## 학습 포인트

1. **SSE는 JSON 응답에 쓰지 않는다**. 구조화 JSON은 동기로 받고, 자연어 단락(요약·답신 본문)만 스트리밍.
2. **순차 처리 + 스레드풀 2**. LLM 외부 API 레이트 리밋을 안전선으로 둔 보수적 기본값. 운영 환경에서 N-way 확장은 명확한 모니터링 후.
3. **Redis Hash가 진행 상태에 최적**. HINCRBY로 워커 경쟁 상태 없이 카운트 가능. 한 번의 HGETALL로 전체 스냅숏.
4. **DLQ는 Redis List로 충분**. 운영 부담을 본격 메시지 브로커보다 가볍게 시작. LPUSH/LRANGE로 단순.
5. **분석 예외만 DLQ로**. 입력 검증 실패는 입력 단계의 사전 검증으로 처리해야지 DLQ에 쌓으면 안 된다.

## eGovFrame 배치실행환경과의 관계

본 챕터는 단순화를 위해 `ThreadPoolTaskExecutor` 기반 비동기 모델을 썼다. 운영 규모가 커지면 다음 두 단계 확장이 자연스럽다.

1. **Spring Batch (eGovFrame 배치실행환경)** — Job/Step/Reader/Processor/Writer 구조로 정형화, 재시작·청크 기반 트랜잭션 지원.
2. **메시지 큐 기반** (Spring Cloud Stream, Kafka·RabbitMQ) — 다중 인스턴스 동시 처리, 백프레셔 자동 관리.

본 챕터의 `DocumentBatchService` 인터페이스를 유지하면 호출자(컨트롤러) 코드가 바뀌지 않는다.

## 다음 단계

10장 "평가·감사·비용 — 공공 거버넌스"로 이어진다. 본 챕터의 분석/초안 로그를 평가 데이터셋으로 환원하고, MDC 기반 감사 로그 표준 + Redis Semantic Cache를 도입한다.
