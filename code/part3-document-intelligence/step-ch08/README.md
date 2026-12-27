# 8장: 공문 자동 분류, 요약과 답신 초안 (3부 시작)

## 이 단계에서 할 수 있는 것

- 수신 공문 1건을 LLM으로 **분류, 요약, 결정사항, 회신유형, 담당부서 후보**까지 한 번에 추출.
- 회신이 필요한 공문에 대해 **공문 격식체 답신 초안**을 자동 생성.
- 2부 RAG 코어(pgvector + KeywordHybridRetriever)를 그대로 재사용해 **내부 규정/과거 회신**을 답신 근거로 부착.
- 분석 결과, 답신 초안 모두 사람 검토 단계를 거친다(Human-in-the-loop).

## 사전 조건

| 항목 | 요구 사항 |
|------|-----------|
| Docker | Redis Stack + pgvector + Ollama (2부 7장 그대로) |
| Java | 17 LTS |
| 적재된 자료 | 2부 6장에서 적재한 `minwon_documents` 테이블 (답신 RAG에 사용) |

## 실행 방법

```bash
docker compose up -d
cp .env.example .env
export OPENAI_API_KEY=sk-...
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

공문 분석 호출:

```bash
curl -X POST http://localhost:8080/api/v2/documents/analyze \
  -H 'Content-Type: application/json' \
  -d @src/main/resources/data/sample-documents/sample-001-budget.json
```

기대 응답 (요약):

```json
{
  "status": "OK",
  "documentId": "행안부-2026-0421",
  "analysis": {
    "category": "DATA_REQUEST",
    "summary": "행정안전부가 2026년 정보화사업 추진실적을 6월 30일까지 제출 요청.",
    "keyDecisions": [
      { "description": "정보화사업 추진실적 작성서식 제출", "dueDate": "2026-06-30" }
    ],
    "replyType": "REPLY_REQUIRED",
    "replyDueDate": "2026-06-30",
    "departmentCandidates": [
      { "departmentName": "정보화담당관실", "reason": "정보화사업 주관 부서", "confidence": 0.95 }
    ],
    "confidence": 0.9
  }
}
```

답신 초안까지 한 번에:

```bash
curl -X POST http://localhost:8080/api/v2/documents/draft-reply \
  -H 'Content-Type: application/json' \
  -d @src/main/resources/data/sample-documents/sample-001-budget.json
```

기대 응답 (요약):

```json
{
  "status": "DRAFTED",
  "documentId": "행안부-2026-0421",
  "analysis": { "...": "..." },
  "draft": {
    "basedOnDocumentId": "행안부-2026-0421",
    "subject": "정보화사업 추진실적 자료 제출 회신",
    "body": "귀 기관의 행정안전부 정보화기획과-2026-0421호와 관련하여 ...",
    "referencedSources": [
      { "sourceId": "...", "title": "정보화 자료 관리 지침 제3조", "snippet": "..." }
    ],
    "generatedAt": "2026-05-25T10:00:00"
  }
}
```

회신이 불필요한 공문(`sample-003-info.json`)은 초안 없이 분석 결과만 반환된다:

```bash
curl -X POST http://localhost:8080/api/v2/documents/draft-reply \
  -H 'Content-Type: application/json' \
  -d @src/main/resources/data/sample-documents/sample-003-info.json
# → status: "NO_REPLY_NEEDED"
```

테스트:

```bash
mvn test
```

## 이전 단계와의 차이 (vs step-ch07-final)

| 항목 | 7장 (2부 완성) | 8장 (3부 시작) |
|------|--------------|--------------|
| 도메인 | 시민 민원 분류 1건 | 수신 공문 분석 (분류+요약+결정+회신+부서 후보) |
| 응답 객체 | `MinwonClassification` (단일 평면) | `DocumentAnalysis` (리스트 + 중첩 record 2개) |
| 답변 | 시민 답변 + Citation | 답신 초안 + ReferencedSource |
| ChatClient | citizen/cited/officer/classifier | + documentAnalysis / replyDraft |
| 새 패키지 | - | `egovframework.springai.document.*` |
| RAG 재사용 | - | `KeywordHybridRetriever`, `EgovMetadataFilterBuilder` 그대로 |

## 학습 포인트

1. **복잡 구조화 응답의 표준**. 리스트 2개 + 중첩 record 2개. Bean Validation의 `@Valid`로 중첩 검증 트리거.
2. **필드 간 의존성 검증**. `DocumentAnalysis#isInternallyConsistent()`: Bean Validation으로 표현 곤란한 규칙은 도메인 메서드에 둔다.
3. **RAG 코어 재사용**. 2부에서 만든 검색, 필터, 청킹이 다른 업무에서도 그대로 재사용된다. 3부에서 새 인프라를 만들지 않는다.
4. **분석 vs 초안 분리**. 분석은 항상, 초안은 회신 필요할 때만. 토큰 비용 절반 이하.
5. **Human-in-the-loop**. 답신 초안에 `[담당자 확인 필요: ...]` 마커 + ReferencedSource 노출. 검토 전 발송 금지가 이 책의 일관 원칙.

## 다음 단계

9장 "스트리밍과 배치 처리"로 이어진다. 이 장의 동기 분석을 **SSE 스트리밍**과 **야간 배치**(eGovFrame 배치실행환경 + Redis 진행상황)로 확장한다.
