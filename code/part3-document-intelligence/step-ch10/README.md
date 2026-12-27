# 챕터 10 — 평가·감사·비용 (2부 완성)

## 이 단계에서 할 수 있는 것

- 모든 LLM 호출에 자동으로 **correlationId**가 부착되어 HTTP 요청 ↔ LLM 호출이 묶여 추적된다.
- **감사 로그**가 Redis ZSET/Hash에 90일 보관되고, correlationId 또는 시간 역순으로 조회 가능.
- **Redis Semantic Cache**가 의미 유사 질의에 자동 적중하여 토큰 비용을 줄인다(임계값 0.93).
- **CostTracker**가 일자별·모델별 토큰 사용량과 추정 USD 비용을 누적한다.
- **EvaluationService**가 정답셋 JSON으로 카테고리·회신유형 정확도를 즉시 측정한다.

## 사전 조건

| 항목 | 요구 사항 |
|------|-----------|
| Docker | Redis Stack + pgvector + Ollama (이전 챕터와 동일) |
| Java | 17 LTS |
| 임베딩 모델 | OpenAI 또는 Ollama 임베딩 모델 활성화 (시맨틱 캐시용) |

## 실행 방법

```bash
docker compose up -d
cp .env.example .env
export OPENAI_API_KEY=sk-...
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

### 분석 호출 (correlationId 자동 부착)

```bash
curl -X POST http://localhost:8080/api/v2/documents/analyze \
  -H 'Content-Type: application/json' \
  -d @src/main/resources/data/sample-documents/sample-001-budget.json \
  -i
# 응답 헤더에 X-Correlation-Id: <uuid> 가 포함된다.
```

### 감사 트레일 조회

```bash
# 최근 감사 로그 20건
curl 'http://localhost:8080/api/v2/governance/audit-logs/recent?limit=20'

# 특정 요청의 모든 LLM 호출
curl 'http://localhost:8080/api/v2/governance/audit-logs/<correlationId>'
```

### 비용 누적 조회

```bash
curl http://localhost:8080/api/v2/governance/cost/today
```

```json
{
  "gpt-4o-mini": {
    "promptTokens": 4520,
    "completionTokens": 1320,
    "calls": 8,
    "estimatedUsd": 0.0015
  }
}
```

### 평가 실행

```bash
curl -X POST 'http://localhost:8080/api/v2/governance/evaluation/run?resource=classpath:data/ground-truth/2026-05-week1.json'
```

```json
{
  "totalCases": 3,
  "categoryAccuracy": "1.000",
  "replyTypeAccuracy": "0.667",
  "mismatches": [
    {
      "documentId": "교육부-2026-3301",
      "expectedReplyType": "INFO_ONLY",
      "actualReplyType": "ACKNOWLEDGE"
    }
  ]
}
```

테스트:

```bash
./mvnw test
```

## 이전 단계와의 차이 (vs step-ch09)

| 항목 | 9장 | 10장 |
|------|------|------|
| correlationId | — | 전 요청 자동 부착 (`X-Correlation-Id`) |
| MDC | — | `%X{correlationId}` 로그에 자동 포함 |
| 감사 로그 | 진행 카운터만 | 입력·응답·모델·토큰·지연·출처를 90일 보관 |
| 시맨틱 캐시 | — | 임베딩 유사도 0.93 임계 |
| 비용 추적 | — | 일자별·모델별 토큰/USD 누적 |
| 평가 | — | 정답셋 JSON 기반 카테고리·회신유형 정확도 |
| 새 패키지 | — | `egovframework.springai.document.governance.*` |

## 학습 포인트

1. **MDC와 correlationId는 둘이 한 쌍**. Filter가 부여하면 모든 로그 라인에 자동 부착. 정보공개 청구 대응의 기본.
2. **데코레이터 + @Primary**로 기존 서비스 호출 흐름을 바꾸지 않고 감사·캐시·비용을 둘러 입힌다.
3. **시맨틱 캐시 임계값은 0.93이 출발선**. 0.95 이상은 효과 작고, 0.90 이하는 의미 다른 응답 누출.
4. **본격 RAGAS는 Python 생태계**. Java 안에선 단순 정답셋 평가로 시작하고, 본격 평가는 감사 로그를 BigQuery로 export 후 별도 파이프라인.
5. **비용 단가는 외부 매핑 테이블**. 코드 안의 하드코딩은 학습용. 운영은 application.yml 또는 별도 KMS.

## 정보공개 청구 대응 시나리오

1. 시민이 "○○시청이 2026-05-10부터 5-12 사이에 내 민원에 답한 LLM 호출 내역"을 청구.
2. 운영자는 그 기간의 감사 로그를 시간 범위로 추출(`ZRANGEBYSCORE`).
3. 응답에 부착된 X-Correlation-Id를 시민 청구서와 매칭.
4. 답변 본문, 사용한 모델, 토큰 수, RAG 자료 출처 ID를 한 PDF 보고서로 제출.

본 챕터의 감사 표준이 위 흐름을 가능하게 한다.

## 개인정보보호위·국정원 가이드 체크리스트

| 체크 항목 | 본 챕터에서 다룬 위치 |
|----------|---------------------|
| PII가 LLM 외부로 흐르지 않는가 | 1부 5장 `PiiMaskAdvisor` (10장에서도 동일 부착) |
| 누가·언제·무엇을 호출했는지 추적되는가 | 본 챕터 `AuditLogStore` + `CorrelationIdFilter` |
| LLM 응답 정확도가 측정되는가 | 본 챕터 `EvaluationService` |
| 토큰 비용이 모니터링되는가 | 본 챕터 `CostTracker` |
| 응답 재현이 가능한가 | 감사 로그의 maskedPrompt + model + temperature |
| 망분리 환경에서 동작하는가 | 1·2장 듀얼 프로파일, Ollama 전환 (15장 본격 다룸) |
| 외부 SDK 사용 시 보안성 검토 | 15장 보안 가이드 |

## 다음 단계

3부 "프로젝트 C — 공공데이터 분석·업무지원 에이전트"로 이어진다. 11장 Tool Calling, 12장 ReAct 에이전트, 13장 MCP. 본 챕터의 거버넌스 표준(MDC + 감사 로그 + 비용 추적)이 3부 모든 챕터에 그대로 적용된다.
