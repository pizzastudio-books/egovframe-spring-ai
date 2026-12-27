# 14장: Spring AI 2.0 + Spring Boot 4.0 미리보기

## 본 모듈의 위치

이 책 1~13장의 베이스라인(eGovFrame 5.0 + Spring Boot 3.5.6 + Spring AI 1.0.x)과 **완전히 분리된 별도 프로젝트**다. eGovFrame이 차세대(Spring Boot 4.0 기반)로 가는 시점을 대비한 학습용 모듈.

- Spring Boot **4.0**
- Spring AI **2.0.0-M8**
- Java **21** (Spring Boot 4.0 최소 요구)
- Jackson **3** (Spring Boot 4.0 표준)
- eGovFrame 부모 POM **미사용** (호환 불가)

## 실행 방법

```bash
cd code/part5-future/step-ch14
export OPENAI_API_KEY=sk-...
mvn spring-boot:run
```

```bash
curl -G 'http://localhost:8080/api/v2/migrate/hello' \
  --data-urlencode 'msg=주민등록증 재발급 절차'
```

## 1.x ↔ 2.0 핵심 차이

| 항목 | 1.x (이 책 베이스라인) | 2.0 (본 모듈) |
|------|----------------------|-------------|
| Spring Boot | 3.5.6 | 4.0 |
| Java | 17 | 21 |
| Jackson | 2.x | 3.x |
| `ChatOptions` 빌더 | `withXxx()` 가능 | `xxx()` 표준 강제 |
| `ChatClient.create(builder)` | 가능 | deprecated → `builder.build()` |
| `PromptChatMemoryAdvisor` | 존재 | 제거 → `MessageChatMemoryAdvisor` 단일화 |
| `disableMemory()` | 메서드명 | `disableInternalConversationHistory()` |
| MCP 패키지 | `org.springaicommunity.mcp` | `org.springframework.ai.mcp.annotation` |
| MCP 기본 전송 | SSE | Streamable HTTP |

자세한 마이그레이션 가이드는 부록 D 참조.

## 본 모듈을 운영에 적용하지 않는다

본 모듈은 **학습 목적**이다. 운영 배포는 다음 조건이 모두 충족된 후에만 권장:

1. eGovFrame 차세대(6.0 또는 next-gen) 릴리스
2. 발주처가 Spring Boot 4.0 베이스라인 명시
3. 사내 운영 인력의 Jackson 3, Java 21 학습 완료

본 조건이 모두 충족되기 전에는 이 책 1~13장의 1.x 베이스라인을 그대로 운영에 사용한다.
