# egovframe-spring-ai

『공공 SI 개발자를 위한 Spring AI』 예제 코드. 피자스튜디오.

장별 Maven 모듈은 `code/` 아래에 있다. 15장은 `code/part4-future/step-ch16-ops/helm/`.

## 사전 조건

- JDK 17 (14장은 21)
- `~/.m2/settings.xml`에 eGovFrame 미러 등록 (예시: `code/part0-intro/step-ch02-environment/docs/maven-mirror-sample.xml`)
- 망분리: Ollama + `qwen3:4b`

## 빌드

```bash
cd code/part1-minwon-assistant/step-ch06 && mvn test

# Redis + pgvector 필요 시
docker compose -f code/docker-compose.verify.yml up -d
```

## 프로파일

- `dev` — OpenAI
- `airgap` / `prod-airgap` — Ollama (`qwen3:4b`)
