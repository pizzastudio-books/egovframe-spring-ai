# 챕터 11 — Tool Calling (3부 시작)

## 이 단계에서 할 수 있는 것

- LLM이 **공공데이터·예산·인사 도구**를 스스로 골라 호출하고, 결과를 합쳐 자연어 응답을 만든다.
- 도구별로 **세분화 권한**(`PUBLIC_DATA_READ`, `BUDGET_READ`, `HR_READ`, `ATTENDANCE_READ`)이 요구된다.
- 권한 거절은 LLM이 "권한이 부족합니다"로 자연스럽게 응답하고, 컨트롤러는 HTTP 403.
- 모든 도구 호출은 10장의 `AuditLogStore`에 같은 correlationId로 묶여 기록된다.

## 사전 조건

| 항목 | 요구 사항 |
|------|-----------|
| Docker | Redis Stack + pgvector + Ollama (1~10장과 동일) |
| Java | 17 LTS |

## 실행 방법

```bash
docker compose up -d
cp .env.example .env
export OPENAI_API_KEY=sk-...
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

### 권한 있는 사용자로 예산 조회

```bash
curl -X POST http://localhost:8080/api/v3/agent/ask \
  -H 'Content-Type: application/json' \
  -H 'X-User-Id: gimjuim' \
  -H 'X-User-Permissions: PUBLIC_DATA_READ,BUDGET_READ' \
  -d '{"question": "정보화담당관실의 올해 예산 집행률은?"}'
```

기대 응답(요약):

```text
{
  "status": "OK",
  "answer": "정보화담당관실의 2026년도 예산 집행률은 76%(집행액 26.6억원/배정 35억원)임을 알려드립니다. (근거: getBudgetSummary)"
}
```

### 권한 없는 사용자로 예산 조회

```bash
curl -X POST http://localhost:8080/api/v3/agent/ask \
  -H 'Content-Type: application/json' \
  -H 'X-User-Id: anonymous' \
  -H 'X-User-Permissions: PUBLIC_DATA_READ' \
  -d '{"question": "정보화담당관실 예산 집행률 알려줘"}'
```

LLM이 도구 호출을 시도하지만 `BUDGET_READ`가 없어 예외 → 자연스럽게 "권한이 부족합니다" 응답.

### 공공데이터 조회 (모든 사용자 허용)

```bash
curl -X POST http://localhost:8080/api/v3/agent/ask \
  -H 'Content-Type: application/json' \
  -H 'X-User-Id: any' \
  -H 'X-User-Permissions: PUBLIC_DATA_READ' \
  -d '{"question": "○○시 인구 알려줘"}'
```

### 감사 트레일 조회

```bash
# 응답 헤더의 X-Correlation-Id를 사용
curl http://localhost:8080/api/v2/governance/audit-logs/<correlationId>
```

LLM 호출 + 도구 호출이 같은 correlationId로 한 화면에 모인다.

테스트:

```bash
./mvnw test
```

## 이전 단계와의 차이 (vs step-ch10)

| 항목 | 10장 | 11장 |
|------|------|------|
| 도구 호출 | 없음 | `@Tool` 메서드 자동 호출 |
| 권한 | — | 도구별 권한 매트릭스 + 헤더 기반 |
| 도구 종류 | — | 공공데이터·예산·인사복무 (Mock) |
| 감사 | LLM 호출만 | + 도구 호출 1건씩 |
| 새 패키지 | — | `egovframework.springai.agent.*` |
| 새 엔드포인트 | — | `/api/v3/agent/ask` |

## 학습 포인트

1. **`@Tool` description은 LLM의 도구 선택 신호**. 한국어로 풀어쓰고, 매개변수마다 `@ToolParam` 설명을 단다.
2. **권한 체크는 도구 메서드 첫 줄에**. AOP로 두면 좋아 보이지만 LLM 응답 메시지가 약해진다 — 메서드 안에서 `requirePermission`을 던지면 LLM이 사용자 친화적으로 변환.
3. **도구 호출도 감사 대상**. 같은 correlationId로 LLM 호출과 도구 호출이 묶여야 정보공개 청구 대응이 완성.
4. **단일 라운드는 60% 시나리오**. "예산 집행률 알려줘"는 도구 한 번이면 끝. 멀티스텝(부서별 비교 후 결정)은 12장.
5. **Mock 우선**. 운영 도입 단계에서 비즈니스 로직은 Mock으로 시연하고, 메서드 본문만 실제 시스템 호출로 교체한다.

## 다음 단계

12장 "ReAct 에이전트로 진화"에서는 본 챕터의 단일 라운드를 **Thought-Action-Observation** 다중 라운드로 확장한다. 무한루프 방지·최대 스텝 제한·의사결정 로그가 핵심.
