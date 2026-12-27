# 6장: 한국어 행정문서 RAG

## 이 단계에서 할 수 있는 것

- pgvector에 ○○시청 조례, 공지를 적재한다.
- 시민 챗봇이 LLM의 학습 지식이 아닌, **적재된 우리 시청 자료**를 근거로 답한다.
- 한국어 조항, 항, 호 구조를 보존한 청킹이 동작한다.
- dev 프로파일에서 OpenAI 임베딩(`text-embedding-3-small`, 1536차원)을 사용한다.
- airgap 프로파일에서 Ollama BGE-M3(1024차원)를 사용한다.

## 사전 조건

| 항목 | 요구 사항 |
|------|-----------|
| Docker | Redis Stack + pgvector + Ollama 컨테이너 |
| Java | 17 LTS |

## 실행 방법

```bash
docker compose up -d
cp .env.example .env
export OPENAI_API_KEY=sk-...
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

샘플 조례 적재:

```bash
curl -X POST http://localhost:8080/api/v1/minwon/rag/ingest/text \
  -H 'Content-Type: application/json' \
  -d @- << 'EOF'
{
  "body": "제1조(목적) 이 조례는 ○○시민의 자전거 이용을 활성화하는 데에 필요한 사항을 정함을 목적으로 한다.\n제3조(시장의 책무) 시장은 자전거 이용을 활성화하기 위하여 다음 각 호의 사항을 추진하여야 한다.\n① 자전거도로의 신설·확충 및 정비\n② 자전거 보관시설의 설치 및 관리",
  "metadata": {
    "lawId": "○○시 자전거 이용 활성화 조례",
    "effectiveDate": "2024-03-01"
  }
}
EOF
```

PDF 적재(준비한 파일의 경로를 지정한다):

```bash
curl -X POST http://localhost:8080/api/v1/minwon/rag/ingest/pdf \
  -H 'Content-Type: application/json' \
  -d '{"path": "/data/jorye.pdf", "metadata": {"source": "sample"}}'
```

RAG 답변 시연:

```bash
curl -G 'http://localhost:8080/api/v1/minwon?persona=citizen' \
  --data-urlencode 'q=자전거도로 정비는 누가 하나요?'
# → "제3조 시장의 책무에 따라 시장은 자전거도로의 신설, 확충 및 정비를 ..."
```

테스트:

```bash
mvn test
```

## 이전 단계와의 차이 (vs step-ch05)

| 항목 | 5장 | 6장 |
|------|------|------|
| 외부 의존 | Redis + Ollama | + pgvector(Postgres) |
| Vector Store | 없음 | pgvector (`minwon_documents`) |
| 임베딩 | 없음 | OpenAI(dev) / BGE-M3(airgap) |
| 시민 Advisor 체인 | PiiMask + Audit + Memory | + QuestionAnswerAdvisor (RAG) |
| 새 패키지 | - | `rag/` (`KoreanChunker`, `EgovDocumentIngestionService`) |
| 새 엔드포인트 | - | `/api/v1/minwon/rag/ingest/{text,pdf}` |

## 학습 포인트

1. **VectorStore = 검색 인덱스**. pgvector는 PostgreSQL + HNSW 인덱스로 운영 친화.
2. **QuestionAnswerAdvisor 한 줄로 RAG**. 시스템 메시지에 검색 결과가 자동 부착.
3. **임베딩 차원 = pgvector dimensions 일치 필수**. dev(1536) vs airgap(1024) 분리.
4. **청킹은 도메인 종속**. 한국어 법령은 조항, 항, 호 보존이 자연스러운 단위.
5. **메타데이터 부착이 7장 필터링의 기반**. lawId, effectiveDate, articleNumber를 처음부터 채운다.

## 다음 장으로

7장 법령, 조례 검색 품질과 근거 인용. 메타 필터링, 하이브리드 검색, 리랭킹, 인용 의무화.
