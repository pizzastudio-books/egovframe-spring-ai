# 코드 예제 작성 가이드 v1.0

`source-code-policy`(4대 강제 규칙)의 구체 실행 가이드. 이 책의 모든 코드 예제는 이 가이드를 따른다.

> 강제 정책 요약: 본 가이드 작성의 전제:
> 1. 완결형 소스코드 (클론하면 바로 빌드, 실행)
> 2. 자세한 한국어 주석 (왜, 언제 케이스인지)
> 3. 본문은 핵심 발췌(40줄 이내) + 파일 경로:줄번호 헤더
> 4. 원고와 코드는 물리적으로 분리 (`manuscript/` ↔ `code/`)

---

## 1. 디렉토리 구조 표준

각 장의 완결형 프로젝트는 다음 구조를 따른다.

```
code/partX/step-chXX/
├── README.md                    # 이 단계 학습 포인트·실행 명령·이전 단계와의 차이
├── pom.xml                      # Maven 단일 선택(빌드 도구 통일)
├── docker-compose.yml           # 의존 서비스(pgvector, Ollama, redis 등) 정의
├── .env.example                 # 외부 LLM 키 등 비밀 변수 예시 (실제 값 X)
├── src/
│   ├── main/
│   │   ├── java/egovframework/springai/{slug}/
│   │   │   ├── App.java
│   │   │   ├── config/
│   │   │   ├── controller/
│   │   │   ├── service/
│   │   │   └── domain/
│   │   └── resources/
│   │       ├── application.yml
│   │       ├── application-dev.yml
│   │       ├── application-airgap.yml   # 망분리 프로파일
│   │       └── data/
│   └── test/
│       └── java/egovframework/springai/{slug}/
└── scripts/                     # 데이터 적재, 마이그레이션 보조 스크립트
```

- **빌드 도구 통일:** 이 책은 **Maven**으로 통일한다. eGovFrame 표준이 Maven 우선이며 공공 SI 현장 비중이 압도적.
- **파일 인코딩:** UTF-8 (BOM 없음).
- **줄바꿈:** LF.

## 2. 패키지, 클래스 명명

### 2.1 패키지

```
egovframework.springai.{chapter-slug}.{layer}
```

예시:
- `egovframework.springai.minwon.controller`
- `egovframework.springai.rag.service`
- `egovframework.springai.agent.tool`

`com.example.demo`, `io.spring.ai.book` 같은 명명 금지. **이 책의 모든 예제는 eGovFrame 패키지 컨벤션을 따른다.**

### 2.2 클래스 명명

**v1.1 갱신:** eGovFrame 공식 샘플(`egovframe-ai-rag`) 패턴을 따라 **`Egov` 접두사**를 사용한다. 단, 도메인 객체(VO, DTO)와 Advisor에는 접두사를 붙이지 않는다.

| 종류 | 패턴 | 예시 |
|------|------|------|
| 컨트롤러 | `Egov{도메인}Controller` | `EgovMinwonController`, `EgovChatController` |
| 서비스 인터페이스 | `Egov{도메인}Service` | `EgovMinwonService`, `EgovRagService` |
| 서비스 구현체 | `Egov{도메인}ServiceImpl` | `EgovMinwonServiceImpl` |
| 설정 | `Egov{기능}Config` | `EgovChatClientConfig`, `EgovVectorStoreConfig`, `EgovRagConfig` |
| 도메인 객체(VO, DTO) | `{도메인}{역할}` | `MinwonRequest`, `MinwonResponse`, `ChatMessageDto` |
| Entity | `{도메인}Entity` | `ChatSessionEntity`, `DocumentHashEntity` |
| Advisor | `{역할}Advisor` | `AuditLogAdvisor`, `PiiMaskAdvisor` |
| 도구(Tool) | `Egov{도메인}Tool` 또는 `{도메인}Functions` | `EgovBudgetTool`, `PublicDataFunctions` |
| 유틸리티 | `Egov{기능}Util` | `EgovDocumentHashUtil`, `EgovPromptEngineeringUtil` |

> **Service/Impl 분리는 권장이지 강제가 아니다.**
> 1, 2장 도입부에서는 eGovFrame 정통 패턴(Service 인터페이스 + ServiceImpl)을 보여준다. 그 이후 장은 학습 부담을 줄이려 단일 클래스로 합쳐 작성해도 좋다. 단, **Egov 접두사와 패키지 컨벤션은 모든 장에서 일관 유지**한다.

## 3. 주석 작성 표준

### 3.1 클래스/메서드 Javadoc

```java
/**
 * 민원 문의에 대해 LLM 응답을 생성한다.
 *
 * <p>일반 ChatModel과 달리 이 서비스는 {@link AuditLogAdvisor}를 통해
 * 모든 호출의 요청·응답을 감사 로그로 남긴다. 공공기관 정보공개 청구 대응을
 * 위한 추적성 확보가 목적이다.</p>
 *
 * <p>망분리 환경에서는 {@code application-airgap.yml} 프로파일 활성화 시
 * 외부 OpenAI 호출 대신 로컬 Ollama로 자동 전환된다.</p>
 *
 * @author 김주임
 * @since 1.0
 */
public class MinwonChatService { ... }
```

### 3.2 인라인 주석

**좋은 인라인 주석의 조건:**

- 메서드 이름이 답하지 못하는 **왜**를 답한다.
- 비자명(non-obvious)한 선택의 사유를 짚는다.
- 공공 환경 특수성(망분리, 감사, PII)을 명시한다.

```java
// 외부 LLM 키가 없는 환경(망분리)에서도 코드가 컴파일·기동되도록
// @ConditionalOnProperty로 Bean을 분기한다. airgap 프로파일은 OllamaChatModel을 사용.
@Bean
@ConditionalOnProperty(name = "spring.ai.provider", havingValue = "openai", matchIfMissing = true)
public ChatModel openAiChatModel(OpenAiChatModel.Builder builder) {
    return builder.build();
}
```

### 3.3 금지되는 주석

```java
// 안티 패턴 — 메서드명을 한국어로 풀어 쓴 주석. 가치 0.
// 사용자 정보를 조회한다
public User getUser(Long id) { ... }

// 안티 패턴 — 너무 일반적인 설명.
// 데이터를 처리한다
public void process(Data d) { ... }
```

## 4. 언어별 스타일

### 4.1 Java

- Java 21 LTS 사용. Record, sealed, pattern matching 활용 환영.
- Lombok 사용. 단 `@Data` 남용 금지(엔티티/VO는 `@Getter @Setter @NoArgsConstructor @AllArgsConstructor`처럼 명시).
- Optional은 반환 타입에만 사용. 필드, 매개변수 금지.
- 들여쓰기 4 spaces.
- import 정렬: java/javax → org → com → egovframework → 같은 프로젝트.

### 4.2 Kotlin (선택)

- Spring AI는 Kotlin도 잘 지원하지만, **이 책의 본문 예제는 Java로 통일**한다.
- 부록 또는 별도 박스에서 "Kotlin이라면 이렇게 됩니다" 형태로 일부 등장 가능.
- 들여쓰기 4 spaces.

### 4.3 YAML (application.yml)

```yaml
# === 주석으로 섹션을 명시한다 ===
spring:
  application:
    name: minwon-assistant
  ai:
    openai:
      # 외부 LLM 호출이 가능한 환경에서만 사용. 망분리에서는 비워둔다.
      api-key: ${OPENAI_API_KEY:}
      chat:
        options:
          model: gpt-4o-mini
          temperature: 0.2   # 행정 답변은 보수적 톤이 필요하다
    vectorstore:
      pgvector:
        dimensions: 1024
        distance-type: COSINE_DISTANCE
```

- 들여쓰기 2 spaces.
- 비밀값은 환경 변수 참조(`${VAR:default}`).
- 섹션마다 한국어 주석으로 의도 설명.

### 4.4 SQL

```sql
-- 민원 카테고리 테이블
-- 망분리 환경에서도 동일 스키마로 동작해야 한다.
CREATE TABLE minwon_category (
    id          BIGSERIAL PRIMARY KEY,
    code        VARCHAR(50) NOT NULL UNIQUE,
    name        VARCHAR(200) NOT NULL,
    parent_id   BIGINT REFERENCES minwon_category(id),
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);
```

- 키워드 대문자, 식별자 소문자 snake_case.
- 칼럼 정렬은 정의→데이터형→제약→기본값 순.

### 4.5 Bash

```bash
#!/usr/bin/env bash
# data-load.sh
# 법령 데이터를 pgvector에 적재한다. 망분리 환경에서는 사전 다운로드된 archive 사용.
set -euo pipefail

DATA_DIR="${DATA_DIR:-./data}"
echo "Loading documents from ${DATA_DIR} ..."
# ... (생략) ...
```

- `set -euo pipefail` 필수.
- 모든 변수는 중괄호 인용 `${VAR}`.

### 4.6 Maven `pom.xml`

- 의존성 버전은 **모두 Spring AI BOM**으로 관리. 개별 버전 명시 금지.
- 부모 POM: `org.springframework.boot:spring-boot-starter-parent` 또는 `egovframework:egov-boot-parent` (확정 후 적용).

## 5. 테스트 작성 규칙

각 `code/partX/step-chXX/`는 다음을 만족해야 한다.

- `src/test/java/...`에 **최소 1개의 통합 테스트**.
- LLM 호출은 `@MockBean` 또는 `WireMock`으로 모킹. 실제 OpenAI 호출 금지(비용, 재현성).
- 검증 라이브러리: **AssertJ** 통일.

```java
@SpringBootTest
class MinwonChatServiceTest {

    @Autowired private MinwonChatService service;

    @MockBean private ChatModel chatModel;

    @Test
    void 민원_문의에_정해진_프롬프트로_응답한다() {
        // given
        when(chatModel.call(any(Prompt.class)))
            .thenReturn(new ChatResponse(List.of(
                new Generation("쓰레기 분리배출 안내입니다."))));

        // when
        String answer = service.answer("쓰레기 배출 어떻게 하나요?");

        // then
        assertThat(answer).contains("분리배출");
    }
}
```

- 테스트 메서드명은 **한국어 _ 분리** 형식. 의도가 즉시 드러나도록.

## 6. `README.md` 표준 (각 step-chXX마다)

```markdown
# 장 XX: [제목]

## 이 단계에서 할 수 있는 것
- ...
- ...

## 실행 방법

### 의존 서비스 기동
\`\`\`bash
docker compose up -d
\`\`\`

### 환경 변수
\`\`\`bash
cp .env.example .env
# .env 파일을 열어 OPENAI_API_KEY 등 채우기
\`\`\`

### 애플리케이션 실행
\`\`\`bash
./mvnw spring-boot:run
\`\`\`

## 이전 단계와의 차이
- `step-ch{XX-1}` 대비 추가/변경된 항목 요약
- ...

## 학습 포인트
1. ...
2. ...
```

## 7. 의존성 베이스라인: 모든 step-chXX의 공통 부모

(추후 `manuscript/resources/baseline-pom.xml`에 단일 출처로 정의한다. Task #3 완료 시 확정.)

---

## 8. 검수 체크 (코드 머지 직전)

- [ ] `./mvnw clean verify` 통과
- [ ] `./mvnw spring-boot:run` 정상 기동
- [ ] `application-airgap.yml`로 기동 가능 (외부 LLM 없이)
- [ ] `README.md`의 모든 명령이 그대로 동작
- [ ] 모든 public 클래스/메서드에 Javadoc
- [ ] 테스트 1개 이상 통과
- [ ] `.env.example`의 모든 키가 `application.yml`에서 참조됨

여덟 항목 모두 ✅ 일 때만 본문 발췌, 집필을 시작한다.
