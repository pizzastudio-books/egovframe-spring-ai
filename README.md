# egovframe-spring-ai

『공공 SI 개발자를 위한 Spring AI』의 예제 코드입니다. 피자스튜디오에서 발행했습니다.

장마다 독립된 Maven 프로젝트가 `code/` 아래에 있습니다. 뒤 장의 프로젝트에는 앞 장의 코드가 모두 들어 있으므로 읽고 있는 장의 폴더만 열면 됩니다.

| 폴더 | 내용 |
| --- | --- |
| `code/part1-intro` | 2장 환경 구축 |
| `code/part2-minwon-assistant` | 3~7장 민원, 법령 어시스턴트 |
| `code/part3-document-intelligence` | 8~10장 공문서 인텔리전스 |
| `code/part4-data-agent` | 11~13장 공공데이터 에이전트 |
| `code/part5-future` | 14장 Spring AI 2.0, 15장 Helm 차트, 16장 운영 설정 |

15장의 Helm 차트는 `code/part5-future/step-ch16-ops/helm/`에 있습니다.

## 사전 조건

- JDK 17 (14장은 21)
- Maven 3.9 이상
- `~/.m2/settings.xml`에 eGovFrame 저장소 등록 (예시: `code/part1-intro/step-ch02-environment/docs/maven-mirror-sample.xml`)
- 5장부터 Docker (Redis, pgvector)
- 망분리 실습: Ollama와 `qwen3:4b`

저장소에는 Maven Wrapper가 없습니다. 설치한 `mvn`으로 실행하거나 2장에서 만든 `mvnw`, `mvnw.cmd`, `.mvn`을 프로젝트 폴더에 복사합니다.

## 테스트와 실행

테스트는 LLM을 호출하지 않으므로 API 키가 없어도 실행할 수 있습니다.

```bash
cd code/part2-minwon-assistant/step-ch06
mvn test
```

애플리케이션은 다음과 같이 실행합니다.

```bash
docker compose up -d
export OPENAI_API_KEY=sk-...
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

장마다 같은 포트(6379, 5432, 11434)를 사용합니다. 다른 장의 예제를 실행하기 전에 `docker compose down`으로 이전 컨테이너를 종료합니다.

## 프로파일

- `dev`: OpenAI
- `airgap`: Ollama (`qwen3:4b`)
- `prod-airgap`: 16장 운영 설정에서 사용하는 이름입니다. `application-airgap.yml`을 기준으로 `application-prod-airgap.yml`을 작성합니다.

## 초판과 달라진 점

초판 1쇄의 코드는 `book-1st` 태그에 있습니다.

폴더 이름의 부 번호가 책의 차례와 같아졌습니다.

| 초판 | 현재 |
| --- | --- |
| `part0-intro` | `part1-intro` |
| `part1-minwon-assistant` | `part2-minwon-assistant` |
| `part2-document-intelligence` | `part3-document-intelligence` |
| `part3-data-agent` | `part4-data-agent` |
| `part4-future` | `part5-future` |

초판에 인쇄된 링크로 접속할 수 있도록 이전 폴더에는 새 위치를 안내하는 `README.md`만 남겼습니다.

`dev` 프로파일의 기본 모델을 `gpt-6-luna`로 변경했습니다. OpenAI는 `gpt-4o-mini`의 API 제공을 2027년 1월 14일에 종료합니다. 초판 코드를 계속 사용하려면 2~13장은 `application-dev.yml`에, 14장은 `application.yml`에 다음 값을 지정합니다. 11~13장은 `AgentChatClientConfig`의 기본 옵션도 `ToolCallingChatOptions`로 변경해야 도구가 호출됩니다.

```yaml
spring:
  ai:
    openai:
      chat:
        options:
          model: gpt-6-luna
          reasoning-effort: none
```

다음 결함을 수정했습니다. 앞 장에서 고친 코드는 뒤 장의 프로젝트에도 반영했습니다.

| 장 | 수정 내용 |
| --- | --- |
| 4장 | 회신 초안이 없는 분류 결과를 반환할 때 발생하던 500 오류 |
| 6장 | `제3조의2` 같은 가지 조항을 별도 청크로 분할 |
| 7장 | 검색 전에 질문의 개인정보 마스킹, `/cited` 전용 ChatClient 추가, 조항 번호와 조례명의 공백 처리 |
| 8장 | 답신 초안의 근거를 검색하기 전에 개인정보 마스킹, 분석 응답에서 내부 검사 결과인 `internallyConsistent` 필드 제외 |
| 9장 | 배치 접수와 진행 중 상태 조회에서 발생하던 500 오류, `null` 문서와 10,000건 초과를 검증하지 않던 문제 |
| 10장 | 캐시와 감사 로그에 저장하는 공문의 개인정보 마스킹, 캐시 결과를 다시 읽지 못하던 오류 |
| 11~13장 | 등록한 도구가 LLM 요청에 포함되지 않아 에이전트가 도구를 호출하지 못하던 문제 |
| 12장 | LLM 호출이 실패한 요청과 `/ask` 요청의 트레이스가 메모리에 남던 문제 |
| 13장 | 요청 헤더나 경로 매개변수로 MCP 토큰 권한을 우회할 수 있던 결함, 401 응답의 한글 깨짐 |
| 15장 | Ollama 복제본이 함께 사용하는 PVC의 접근 모드와 StorageClass |
| 16장 | 비용 알림의 합산 기준, 메트릭을 제공하지 않는 수집 대상 제외 |
