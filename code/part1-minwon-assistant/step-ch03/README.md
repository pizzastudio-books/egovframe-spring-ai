# 챕터 3 — 첫 챗봇: 행정 민원 응답

## 이 단계에서 할 수 있는 것

- 두 가지 페르소나(시민·민원관) 분기를 갖춘 첫 행정 민원 챗봇을 띄운다.
- `PromptTemplate` 변수 치환(`{orgName}`, `{today}`, `{channel}` 등)을 사용한다.
- 같은 LLM 모델로도 페르소나에 따라 답변 톤이 달라지는 것을 손으로 확인한다.
- 2장 듀얼 LLM 설정(dev/airgap) 위에서 시스템 메시지를 호출 시점에 동적으로 만든다.

## 사전 조건

| 항목 | 요구 사항 |
|------|-----------|
| Java | 17 LTS |
| Maven | 3.9+ |
| Docker (옵션) | 망분리 시연 시 Ollama 컨테이너 기동 |
| OpenAI API Key (옵션) | dev 프로파일 사용 시 |

## 실행 방법

### 1. 환경변수 준비

```bash
cp .env.example .env
# .env 편집 후
export $(grep -v '^#' .env | xargs)
```

### 2-A. 외부 LLM(OpenAI)로 실행

```bash
export OPENAI_API_KEY=sk-...
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

다른 터미널에서 두 페르소나 비교:

```bash
# 시민 페르소나
curl 'http://localhost:8080/api/v1/minwon?persona=citizen&q=주민등록증을 잃어버렸어요. 어떻게 해야 하나요?'

# 민원관 페르소나 (회신 초안)
curl 'http://localhost:8080/api/v1/minwon?persona=officer&q=주민등록증 분실 회신 초안을 작성해 주세요.'
```

POST 요청:

```bash
curl -X POST http://localhost:8080/api/v1/minwon \
  -H 'Content-Type: application/json' \
  -d '{
    "persona": "citizen",
    "question": "기초연금 신청은 어디서 하나요?",
    "channel": "전화",
    "category": "복지"
  }'
```

### 2-B. 망분리(Ollama)로 실행

```bash
docker compose up -d
docker compose exec ollama ollama pull qwen3:4b     # 첫 1회 (약 3GB)
./mvnw spring-boot:run -Dspring-boot.run.profiles=airgap
```

같은 `curl` 명령으로 동작 확인.

### 3. 테스트

```bash
./mvnw test
```

실제 LLM 호출 없이 7개 이상의 테스트가 통과해야 정상.

## 이전 단계와의 차이 (vs step-ch02-environment)

| 항목 | 2장 | 3장 |
|------|------|------|
| 패키지 | `egovframework.springai.environment` | `egovframework.springai.minwon` |
| ChatClient 빈 | 1개 (시스템 메시지 고정) | 2개 (시민/민원관, 시스템 메시지는 호출 시점 렌더) |
| 시스템 메시지 | 정적 문자열 | `PromptTemplate` 변수 치환 |
| 입력 | `msg` 단일 문자열 | `persona`·`question`·`channel`·`category` |
| 도메인 메타 | 없음 | `egov.minwon.*` (기관명·전화) |
| 엔드포인트 | `/api/v1/hello` | `/api/v1/minwon` |

## 학습 포인트

1. **시스템 메시지는 역할을 부여하는 핵심 표면** — 시민·민원관 두 페르소나가 같은 모델에서 어떻게 다른 응답을 만드는지 손으로 본다.
2. **PromptTemplate은 자산이다** — 코드 안에 흩어진 문자열 대신 한 곳(`MinwonPromptTemplates`)에 모으면, 7장에서 근거 인용 의무화 같은 규칙을 추가할 때 한 군데만 고치면 된다.
3. **두 ChatClient 빈** — 같은 ChatModel을 공유하지만 다른 Advisor·다른 ChatMemory를 누적할 준비. 5장에서 진가 발휘.
4. **ConfigurationProperties로 도메인 메타 분리** — 시청·구청 단위로 기관명·전화가 다른 현실에 대응.

## 다음 챕터로

4장 [구조화 응답으로 행정 데이터 다루기](../../../manuscript/part1-minwon-assistant/ch04-structured-output.md). 코드는 `code/part1-minwon-assistant/step-ch04/`에서 이어진다. 텍스트 응답 한 줄로는 표현할 수 없는 "분류·우선순위·담당부서"를 `StructuredOutputConverter`로 처리한다.

---

## 미니 미션 해답 힌트

**미션 1.** `MinwonPromptTemplates.CITIZEN_SYSTEM_TEMPLATE`에서 "60대 이상 어르신도 이해할 수 있어야 합니다" 규칙을 삭제하고 `gpt-4o-mini`/`qwen3:4b` 양쪽에서 같은 질문을 비교해 보자. 5문장 응답이 어떻게 더 형식적으로 바뀌는지를 본다.

**미션 2.** 시민 ChatClient에 `defaultSystem("...영어로만 답하세요...")`를 추가해 보자. 호출 시점에 우리가 다시 `system(...)`을 부르면 어느 쪽이 이기는지 확인. Spring AI 1.0.x의 동작은 "호출 시점 system이 default를 덮어쓴다"이다.
