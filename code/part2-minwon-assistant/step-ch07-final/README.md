# 7장: 법령, 조례 검색 품질과 근거 인용 (2부 최종)

## 이 단계에서 할 수 있는 것

- `/api/v1/minwon/cited`는 답변과 함께 **근거 조항을 `citations` 배열로 반환**한다.
- 검색 결과가 0개이면 챗봇이 **답하지 않고** 민원실 안내로 폴백한다.
- `effectiveDate ≤ 오늘`인 자료만 검색해 아직 시행되지 않은 조항을 제외한다.
- 사용자 질의에 명시된 "제3조", "○○ 조례"가 메타와 매칭되면 부스트된다.
- `/api/v1/minwon/retrieval/inspect`로 검색 결과를 LLM 호출 없이 디버깅한다.

## 사전 조건

| 항목 | 요구 사항 |
|------|-----------|
| Docker | Redis Stack + pgvector + Ollama |
| Java | 17 LTS |
| 적재된 자료 | 6장에서 적재한 minwon_documents 테이블 (또는 같은 스키마로 다시 적재) |

## 실행 방법

```bash
docker compose up -d
cp .env.example .env
export OPENAI_API_KEY=sk-...
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

샘플 조례 적재(6장 컨트롤러 그대로 사용):

```bash
curl -X POST http://localhost:8080/api/v1/minwon/rag/ingest/text \
  -H 'Content-Type: application/json' \
  -d '{
    "body": "제1조(목적) ...\n제3조(시장의 책무) 시장은 ... 자전거도로의 신설·확충 및 정비",
    "metadata": {
      "lawId": "○○시 자전거 이용 활성화 조례",
      "effectiveDate": "2024-03-01",
      "department": "도로교통과"
    }
  }'
```

인용 답변 호출:

```bash
curl -X POST http://localhost:8080/api/v1/minwon/cited \
  -H 'Content-Type: application/json' \
  -d '{"sessionId":"demo","question":"자전거도로 정비는 누가 하나요?"}'
```

기대 응답:

```json
{
  "answer": "○○시 자전거 이용 활성화 조례 제3조 시장의 책무에 따라 시장이 자전거도로의 신설·확충 및 정비를 추진합니다 ...",
  "citations": [
    {
      "lawId": "○○시 자전거 이용 활성화 조례",
      "articleNumber": "제3조",
      "articleTitle": "시장의 책무",
      "effectiveDate": "2024-03-01"
    }
  ],
  "status": "OK"
}
```

근거가 없는 질문:

```bash
curl -X POST http://localhost:8080/api/v1/minwon/cited \
  -H 'Content-Type: application/json' \
  -d '{"sessionId":"demo","question":"우주에서 자전거 타도 되나요?"}'
# → status: "NO_EVIDENCE"
```

검색 디버깅:

```bash
curl -G 'http://localhost:8080/api/v1/minwon/retrieval/inspect?topK=4' \
  --data-urlencode 'q=자전거 보관시설' \
  --data-urlencode 'department=도로교통과'
```

테스트:

```bash
mvn test
```

## 이전 단계와의 차이 (vs step-ch06)

| 항목 | 6장 | 7장 |
|------|------|------|
| 검색 | pgvector 시맨틱 only | 시맨틱 + 키워드 부스트 하이브리드 |
| 필터 | 없음 | effectiveDate, lawId, department |
| 답변 거부 | 검색 0개여도 LLM 자기 지식 | 검색 0개 → status: NO_EVIDENCE |
| 근거 인용 | LLM 자유 형식 | 응답에 citations 배열 자동 |
| ChatClient | citizen/officer/classifier | + cited(RAG Advisor 제외) |
| 새 패키지 추가 | - | `rag/` 안에 3개 새 클래스 |
| 새 엔드포인트 | - | `/cited`, `/retrieval/inspect` |

## 학습 포인트

1. **메타데이터 필터링 = 검색 정확도의 70%**. 시행일, 법령, 부서로 절반 이상 거른 뒤 임베딩 유사도.
2. **하이브리드 검색**. 시맨틱 + 키워드. 한국어 행정 도메인에서 사용자가 "조례 제3조"를 명시할 때 결정적.
3. **"근거 없으면 답하지 않는다"**. NO_EVIDENCE 폴백이 환각 방어의 마지막 보루.
4. **출처 인용 = 정보공개 청구 대응**. citations 배열을 검토 UI, 감사 로그에 그대로 노출.
5. **inspect 엔드포인트가 운영 RAG 품질 개선의 핵심**. LLM 호출 없이 검색만 확인.

## 2부 완성형 데모 시나리오

1. 6장 컨트롤러로 ○○시 조례 1~3개 적재.
2. 시민 페르소나로 `/api/v1/minwon/cited` 호출: 모든 응답에 citations 자동.
3. 같은 sessionId로 두 번 호출: ChatMemory가 맥락 이어 받음 (5장 회귀).
4. 시민이 PII가 섞인 질문 → AuditLogAdvisor가 마스킹된 메시지를 기록 (5장 회귀).
5. `/api/v1/minwon/classify`로 분류: 4장 회귀.
6. `/api/v1/minwon/retrieval/inspect`로 검색 결과 디버깅.

이 장까지의 코드가 2부 "민원, 법령 어시스턴트" 완성형이다. 3부(공문서 인텔리전스)는 본 코드를 기반으로 시작한다.

## 다음 단계

8장 "공문 자동 분류, 요약과 답신 초안"으로 이어진다. 2부의 RAG 코어를 그대로 재사용한다.
