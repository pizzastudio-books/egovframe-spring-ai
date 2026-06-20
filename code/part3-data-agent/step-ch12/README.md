# 챕터 12 — ReAct 에이전트로 진화

## 이 단계에서 할 수 있는 것

- LLM이 **여러 도구를 단계별로 호출**해 복합 질의에 답한다.
- **의사결정 트레이스**(Thought-Action-Observation)가 API 응답에 포함된다.
- **최대 스텝(기본 6)** 와 **반복 호출 한도(기본 3)** 가드가 무한 루프를 방어한다.
- 가드 발동 시 LLM이 자연스럽게 결과를 정리·마무리하거나, 컨트롤러가 안전한 한국어 메시지로 응답.

## 사전 조건

| 항목 | 요구 사항 |
|------|-----------|
| Docker | Redis Stack + pgvector + Ollama (1~11장과 동일) |
| Java | 17 LTS |

## 실행 방법

```bash
docker compose up -d
cp .env.example .env
export OPENAI_API_KEY=sk-...
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

### 멀티스텝 질의 — "집행률 최저 부서는?"

```bash
curl -X POST http://localhost:8080/api/v3/agent/ask-react \
  -H 'Content-Type: application/json' \
  -H 'X-User-Id: gimjuim' \
  -H 'X-User-Permissions: BUDGET_READ' \
  -d '{"question": "올해 예산 집행률이 가장 낮은 부서는 어디고, 집행액은 얼마야?"}'
```

기대 응답(요약):

```text
{
  "status": "OK",
  "answer": "올해 예산 집행률이 가장 낮은 부서는 인사담당관실(38.0%, 집행액 3.72억원/배정 9.8억원)임을 알려드립니다.",
  "steps": [
    {"stepNumber": 1, "toolName": "listAllBudgetSummaries",
     "arguments": "(no-args)", "observation": "[BudgetSummary[...]]", "success": true},
    {"stepNumber": 2, "toolName": "getBudgetSummary",
     "arguments": "departmentCode=DEPT_HR", "observation": "BudgetSummary[...]", "success": true}
  ]
}
```

### 권한 변동 시나리오

```bash
# BUDGET_READ 없는 사용자가 동일 질문 → LLM이 권한 부족을 안내, 도구 호출 안 함.
curl -X POST http://localhost:8080/api/v3/agent/ask-react \
  -H 'X-User-Id: anonymous' \
  -H 'X-User-Permissions: PUBLIC_DATA_READ' \
  ...
```

### 루프 가드 시연

```bash
# 임의로 max-steps를 2로 낮춰 두면 빠르게 ABORTED를 본다.
EGOV_REACT_MAX_STEPS=2 ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

테스트:

```bash
./mvnw test
```

## 이전 단계와의 차이 (vs step-ch11)

| 항목 | 11장 | 12장 |
|------|------|------|
| 라운드 | 단일 (도구 0~1회) | 다중 (도구 N회) |
| 응답 | answer만 | answer + steps 트레이스 |
| 루프 방어 | — | max-steps + max-repeated-calls |
| 새 패키지 | — | `egovframework.springai.agent.react.*` |
| 새 엔드포인트 | — | `/api/v3/agent/ask-react` |
| 11장 엔드포인트 | `/ask` | 그대로 호환 (단일 라운드 유지) |

## 학습 포인트

1. **멀티스텝은 Spring AI가 자동**으로 한다. 우리가 만들 것은 트레이스·가드뿐.
2. **트레이스 키 = correlationId**. 10장 MDC 패턴을 그대로 재사용.
3. **루프 가드는 메서드 첫 줄에**. `ToolInvocationAuditor.audit`이 도구 실행 전 가드를 던지면 LLM이 받아 흐름을 마무리한다.
4. **시스템 메시지에 "단계별로"를 명시**. 이 한 줄이 multi-step 의도를 LLM에 정확히 전달.
5. **응답 트레이스는 운영 콘솔의 1차 디버그 도구**. 어디서 잘못 결정했는지 한눈에 보인다.

## ReAct vs 단순 Tool Calling 결정 가이드

| 시나리오 | 권장 |
|---------|------|
| "예산 알려줘" | 11장 (`/ask`) — 단일 라운드 |
| "최저 부서는?" | 12장 (`/ask-react`) — 멀티스텝 |
| 배치(야간 1,000건) | 11장 단일 라운드 + 9장 배치 |
| 사용자 대화 (멀티턴) | 11장 + ChatMemory (5장 패턴) |

## 다음 단계

13장 "MCP로 에이전트를 외부에 노출"에서는 본 챕터의 도구·에이전트를 **MCP 프로토콜**로 다른 부서·다른 시스템에서 호출할 수 있게 만든다.
