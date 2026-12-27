# 챕터 2 — eGovFrame 5.0 + Spring AI 통합 환경 첫 셋업

## 이 단계에서 할 수 있는 것

- 전자정부표준프레임워크 5.0.0 부모 POM 위에서 Spring AI 1.0.x 의존성을 깨끗하게 해석한다.
- 외부 LLM(OpenAI)과 망분리 LLM(Ollama)을 프로파일 전환만으로 바꿔 호출한다.
- `ChatClient`를 이용한 첫 동기 LLM 호출에 성공한다.
- 단위 테스트로 실제 LLM API를 호출하지 않고 서비스 동작을 검증한다.

## 사전 조건

| 항목 | 요구 사항 |
|------|-----------|
| Java | 17 LTS (Temurin 또는 OpenJDK 권장) |
| Maven | 3.9+ |
| Docker (옵션) | 망분리 시연 시 Ollama 컨테이너 기동 |
| OpenAI API Key (옵션) | 외부망 dev 프로파일 사용 시 |

## 실행 방법

### 1. 환경변수 준비

```bash
cp .env.example .env
# .env 를 편집해 OPENAI_API_KEY 등을 채운다 (선택)
export $(grep -v '^#' .env | xargs)
```

### 2-A. 외부 LLM(OpenAI)으로 실행

```bash
export OPENAI_API_KEY=sk-...
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

다른 터미널에서 동작 확인:

```bash
curl 'http://localhost:8080/api/v1/hello?msg=주민등록증 재발급 절차를 알려주세요'
```

### 2-B. 망분리(Ollama)로 실행

```bash
# Ollama 컨테이너 기동
docker compose up -d
docker compose exec ollama ollama pull qwen3:4b     # 첫 1회 (약 3GB)

# Spring Boot 실행 (airgap 프로파일)
./mvnw spring-boot:run -Dspring-boot.run.profiles=airgap
```

동작 확인은 2-A와 동일.

### 3. 테스트 실행

```bash
./mvnw test
```

실제 LLM 호출 없이 통과해야 정상이다.

## 이전 단계와의 차이

본 챕터는 본 서적의 **첫 코드 프로젝트**다. 이전 단계가 없다. 다음 챕터(`step-ch03-first-chatbot`)는 이 프로젝트의 ChatClient 위에 PromptTemplate과 시스템 메시지를 본격 활용한 민원 응답 챗봇을 얹는다.

## 학습 포인트

1. **eGovFrame 5.0 부모 POM의 가치** — 별도 BOM 설정 없이 Spring Boot·Spring AI·Spring Security 모든 버전이 일관 관리됨.
2. **프로파일 분리로 망분리 대응** — `application-dev.yml`과 `application-airgap.yml`을 분리해 환경변수 한 줄로 모델 전환.
3. **ChatClient의 fluent API** — `prompt() → user() → call() → content()` 패턴. 다음 챕터부터 여기에 PromptTemplate·Advisor·Memory가 누적된다.
4. **테스트는 LLM을 모킹** — 실제 호출 없이 fluent 체인을 검증하는 패턴.

## 책임 분담

본 챕터의 코드는 공동 작업물이다. 다음 챕터부터 부별 저자에게 위임된다.

## 다음 챕터로

3장 [첫 챗봇 — 행정 민원 응답](../../../manuscript/part1-minwon-assistant/ch03-first-chatbot.md)으로 이어진다. 코드는 `code/part1-minwon-assistant/step-ch03/`에서 이어진다.
