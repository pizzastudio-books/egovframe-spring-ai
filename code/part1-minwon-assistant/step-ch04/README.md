# 챕터 4 — 구조화 응답으로 행정 데이터 다루기

## 이 단계에서 할 수 있는 것

- 시민이 작성한 자연어 민원 본문을 `MinwonClassification` 도메인 객체로 분류한다.
- `StructuredOutputConverter`(`BeanOutputConverter`)로 LLM JSON 응답을 자바 객체로 매핑한다.
- Bean Validation(`@NotBlank`·`@Size`)이 실패하면 자동 재시도가 동작한다.
- 분류 전용 ChatClient에 `temperature: 0.0`을 부여해 동일 본문엔 동일 분류를 받는다.
- 3장의 시민·민원관 대화 엔드포인트(`/api/v1/minwon`)는 그대로 유지된다.

## 사전 조건

| 항목 | 요구 사항 |
|------|-----------|
| Java | 17 LTS |
| Maven | 3.9+ |
| Docker (옵션) | 망분리 시연 시 Ollama 컨테이너 기동 |
| OpenAI API Key (옵션) | dev 프로파일 |

## 실행 방법

```bash
cp .env.example .env
export OPENAI_API_KEY=sk-...
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

분류 호출:

```bash
curl -X POST http://localhost:8080/api/v1/minwon/classify \
  -H 'Content-Type: application/json' \
  -d '{"body": "쓰레기가 며칠째 안 수거되고 있어요. 어디에 연락해야 하나요?"}'
```

기대 응답:

```json
{
  "raw": {
    "summary": "쓰레기 미수거 민원",
    "category": "환경위생",
    "priority": "보통",
    "departmentCandidates": ["환경위생과"],
    "confidence": 0.9,
    "draftReply": "안녕하세요. 쓰레기 미수거에 대해..."
  },
  "category": "환경위생",
  "categoryEnum": "ENVIRONMENT",
  "priority": "보통",
  "priorityEnum": "NORMAL",
  ...
}
```

3장 대화 엔드포인트도 동일하게 동작:

```bash
curl 'http://localhost:8080/api/v1/minwon?persona=citizen&q=주민등록증을 잃어버렸어요'
```

망분리(Ollama):

```bash
docker compose up -d
docker compose exec ollama ollama pull qwen3:4b
./mvnw spring-boot:run -Dspring-boot.run.profiles=airgap
```

```bash
./mvnw test
```

## 이전 단계와의 차이 (vs step-ch03)

| 항목 | 3장 | 4장 |
|------|------|------|
| 응답 타입 | 자연어 텍스트 | `MinwonClassification` POJO |
| ChatClient 빈 수 | 2개 | 3개 (+ classifier) |
| temperature | 글로벌 (0.3) | classifier만 0.0 |
| 도메인 enum | 없음 | `MinwonCategory`·`Priority`·`Department` |
| 응답 검증 | 없음 | `Validator`로 `@NotBlank`·`@Size` 검증 + 재시도 |
| 엔드포인트 | `/api/v1/minwon` | + `/api/v1/minwon/classify` |

## 학습 포인트

1. **StructuredOutputConverter** — LLM의 자연어 응답을 자바 객체로 매핑하는 표준 표면.
2. **enum vs 한국어 라벨** — LLM은 한국어 라벨을 더 안정적으로 출력한다. enum 변환은 우리 측에서.
3. **분류 ChatClient는 다른 빈** — temperature·시스템 메시지·옵션이 대화용과 완전히 다르다.
4. **재시도는 Validator 결과로** — JSON 파싱 성공 + 검증 실패 케이스를 둘 다 잡는다.

## 다음 챕터로

5장 [대화 기억과 Advisor — 공공 감사 대응](../../../manuscript/part1-minwon-assistant/ch05-memory-advisor.md). Redis Stack 기반 ChatMemory와 감사·PII 마스킹 Advisor를 도입한다.
