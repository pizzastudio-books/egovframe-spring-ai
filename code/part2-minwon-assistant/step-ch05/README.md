# 5장: 대화 기억과 Advisor: 공공 감사 대응

## 이 단계에서 할 수 있는 것

- 시민이 sessionId를 유지하면서 이전 질문 맥락을 이어 물을 수 있다.
- Redis Stack 기반 `ChatMemoryRepository`에 대화를 저장해 여러 서버에서 공유한다. 만료 시간은 지정하지 않았다.
- 모든 LLM 호출이 감사 로그(auditId, 사용자 메시지, 응답, 토큰)에 자동 기록된다.
- 주민등록번호, 전화, 이메일이 LLM에 도달하기 전에 자동 마스킹된다.
- 분류 ChatClient는 메모리, Advisor를 두지 않는다. 책임 분리.

## 사전 조건

| 항목 | 요구 사항 |
|------|-----------|
| Docker | 필수: Redis Stack + Ollama 컨테이너 |
| Java | 17 LTS |

## 실행 방법

```bash
docker compose up -d   # redis, ollama (필요 시) 함께 기동
cp .env.example .env
export OPENAI_API_KEY=sk-...
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

같은 sessionId로 두 번 호출:

```bash
SID="sess-$(date +%s)"
curl -G "http://localhost:8080/api/v1/minwon?persona=citizen&sessionId=${SID}" \
  --data-urlencode 'q=주민등록증을 잃어버렸어요'
curl -G "http://localhost:8080/api/v1/minwon?persona=citizen&sessionId=${SID}" \
  --data-urlencode 'q=그러면 그건 얼마예요?'
# 두 번째 호출에서 LLM이 "주민등록증 재발급 수수료"를 기억하고 답한다.
```

PII 마스킹 시연:

```bash
curl -G 'http://localhost:8080/api/v1/minwon?persona=citizen' \
  --data-urlencode 'q=저는 홍길동 901101-1234567 010-1234-5678 입니다. 주민등록증 재발급 해주세요'
# 감사 로그에 901101-1******, 010-****-**** 만 남는다.
```

테스트:

```bash
mvn test
```

## 이전 단계와의 차이 (vs step-ch04)

| 항목 | 4장 | 5장 |
|------|------|------|
| 외부 의존 | Ollama만 | Redis Stack + Ollama |
| ChatMemory | 없음 | `MessageWindowChatMemory` (윈도우 20) on Redis |
| Advisor 체인 | 없음 | `PiiMask → AuditLog → ChatMemory` |
| `EgovMinwonService.reply` 시그니처 | `(persona, q, ch, cat)` | `(persona, sessionId, q, ch, cat)` |
| 감사 로그 키 | 없음 | `auditId` (UUID, MDC) |

## 학습 포인트

1. **Advisor는 LLM 호출의 미들웨어다.** PiiMask → AuditLog → ChatMemory 순서로 누적된다.
2. **`ChatMemory.CONVERSATION_ID`**: `.advisors(a -> a.param(...))`로 호출 시점에 세션 분리.
3. **`MessageWindowChatMemory`**: 윈도우 크기로 토큰 비용, 관련성 균형. 이 장은 20.
4. **저장소는 Redis**: 여러 서버에서 대화를 공유하고, 키의 만료 시간을 지정할 수 있다.
5. **PII 마스킹은 Advisor 0번**: 다른 Advisor가 원본 PII를 보지 못해야 한다.

## 다음 장으로

6장 한국어 행정문서 RAG. pgvector, 임베딩, 청킹, HWP 처리.
