# 13장: MCP로 에이전트를 외부에 노출 (4부 완성)

## 이 단계에서 할 수 있는 것

- 11, 12장의 도구를 MCP(Model Context Protocol)의 도구 조회와 호출 방식을 단순화한 **HTTP 엔드포인트**로 외부에 공개한다.
- 다른 부서, 다른 기관 시스템이 `/mcp/tools/list`로 도구를 발견하고 `/mcp/tools/call`로 호출한다.
- **Bearer 토큰 인증** + **토큰별 권한 매핑**으로 부서별 접근 통제.
- MCP 호출도 11, 12장의 권한, 감사, 루프 가드를 그대로 통과한다.

## 사전 조건

| 항목 | 요구 사항 |
|------|-----------|
| Docker | Redis Stack + pgvector + Ollama (1~12장과 동일) |
| Java | 17 LTS |

## 이 장의 실용주의

이 장은 MCP의 `tools/list`와 `tools/call`을 단순화한 학습용 HTTP 서버를 구현한다. JSON-RPC 메시지와 표준 전송 방식은 구현하지 않았으므로 MCP 클라이언트를 바로 연결할 수는 없다. 실제 운영에서는 Spring AI 공식 MCP 스타터(`spring-ai-starter-mcp-server-webmvc`)를 사용한다. 이 장 자체 구현의 학습 가치:

1. **MCP 메시지 구조의 핵심**: tools/list, tools/call이 무엇을 주고받는지.
2. **권한, 감사 통합 흐름**: MCP 진입점에 토큰 인증을 추가하고 기존 도구 코드는 그대로 사용한다.
3. **공식 스타터 이전 경로**: 이 장의 인터페이스를 유지한 채 진입점만 교체.

## 실행 방법

```bash
docker compose up -d
cp .env.example .env
export OPENAI_API_KEY=sk-...
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

### 도구 목록 조회

```bash
curl -H 'Authorization: Bearer TOKEN_PLANNING' \
     http://localhost:8080/mcp/tools/list
```

기대 응답(요약):

```text
{
  "count": 5,
  "tools": [
    {
      "name": "searchPublicIndicator",
      "description": "공공데이터포털(data.go.kr)에서 행정구역별 ...",
      "parameters": [
        {"name": "indicator", "type": "java.lang.String", "description": "...", "required": true},
        {"name": "region", "type": "java.lang.String", "description": "...", "required": false}
      ]
    },
    ...
  ]
}
```

### 도구 호출

```bash
curl -X POST http://localhost:8080/mcp/tools/call \
  -H 'Authorization: Bearer TOKEN_PLANNING' \
  -H 'Content-Type: application/json' \
  -d '{
    "name": "getBudgetSummary",
    "arguments": {"departmentCode": "DEPT_IT"}
  }'
```

응답:

```text
{
  "name": "getBudgetSummary",
  "result": {
    "departmentCode": "DEPT_IT",
    "departmentName": "정보화담당관실",
    "fiscalYear": 2026,
    "totalBudgetKrw": 3500000,
    "executedKrw": 2660000,
    "executionRate": 0.76
  },
  "error": null,
  "success": true
}
```

### 권한 거절 시나리오

```bash
# TOKEN_HR에는 BUDGET_READ가 없다 → 403
curl -X POST http://localhost:8080/mcp/tools/call \
  -H 'Authorization: Bearer TOKEN_HR' \
  -H 'Content-Type: application/json' \
  -d '{"name": "getBudgetSummary", "arguments": {"departmentCode": "DEPT_IT"}}'
```

### 토큰 누락

```bash
curl -X POST http://localhost:8080/mcp/tools/call \
  -H 'Content-Type: application/json' \
  -d '{"name": "getBudgetSummary", "arguments": {"departmentCode": "DEPT_IT"}}'
# 401 Unauthorized
```

### 헬스 체크 (인증 불요)

```bash
curl http://localhost:8080/mcp/health
```

테스트:

```bash
mvn test
```

## 이전 단계와의 차이 (vs step-ch12)

| 항목 | 12장 | 13장 |
|------|------|------|
| 도구 노출 | 내부 ChatClient만 | + 외부 MCP HTTP 엔드포인트 |
| 인증 | 헤더(X-User-Id) | + Bearer 토큰 |
| 권한 매핑 | 헤더 권한 목록 | + 토큰→권한 정적 매핑 |
| 새 패키지 | - | `egovframework.springai.agent.mcp.*` |
| 새 엔드포인트 | - | `/mcp/tools/list`, `/mcp/tools/call`, `/mcp/health` |

## 학습 포인트

1. **MCP는 "도구의 표준 노출 프로토콜"**. LLM 호스트(다른 부서 시스템)가 우리 도구를 발견, 호출하는 약속.
2. **자체 구현 vs 공식 스타터**: 학습은 자체 구현, 운영은 공식 스타터.
3. **권한, 감사 흐름은 그대로 재사용**. 도구 클래스와 감사 코드는 그대로 두고, `UserContextFilter`만 바꿨다. 토큰 인증을 사용하면 `/mcp/` 경로를 제외하고, `egov.mcp.auth.enabled=false`이면 다른 API와 같이 헤더 권한을 적용한다.
4. **토큰별 권한 매핑**: 부서, 기관별 도구 접근 제어의 표준 패턴.
5. **인증, 도구 호출 분리**: Filter에서 인증, Controller에서 호출. 책임 명확.

## 공식 Spring AI MCP 스타터로 이전하기

이 장 코드의 인터페이스(`McpToolRegistry`, `McpServerController`)를 유지하면서 진입점만 교체한다.

1. `pom.xml`에 `spring-ai-starter-mcp-server-webmvc` 추가.
2. 이 장의 `McpToolRegistry`를 제거하고 Spring AI의 `ToolCallbackProvider`로 도구 노출.
3. `McpAuthFilter`는 그대로 유지: Spring AI의 SSE/HTTP 엔드포인트도 표준 Servlet Filter 적용 가능.
4. 도구 클래스(`BudgetTools`, `HrTools`, `PublicDataTools`)는 그대로 사용한다.

## 4부 완성: 통합 시나리오

이 장까지 끝낸 4부 시스템은 다음 통합 시나리오가 동작한다.

> **정책 영향 사전분석 어시스턴트.**
> "복지정책과 예산 집행률이 76% 인데, 인근 시군 출생아 수 추세와 비교했을 때 ..." 같은 복합 질의를 12장의 `/api/v3/agent/ask-react`로 보내면 에이전트가 도구 여러 개를 단계별로 호출해 답을 만든다. 다른 부서의 에이전트는 `/mcp/tools/call`로 필요한 도구를 하나씩 호출한다.

## 다음 단계

5부 "미래, 운영, 보안 (공공 특화)"로 이어진다.

- **14장 Spring AI 2.0과 eGovFrame의 미래**: Spring Boot 4.0, Jackson 3, MCP 패키지 이동 등 호환성 매핑.
- **15장 망분리 환경의 LLM 배포**: sLLM 비교, vLLM/Ollama/llama.cpp 가이드.
- **16장 운영, 관측, 재해복구**: Prometheus, Helm, 국정원 보안 체크리스트.

코드는 `code/part5-future/step-ch14/`에서 이어진다.
