# 예제 코드의 패키지와 클래스 이름

2장부터 13장까지의 예제에 적용한 규칙입니다. 14장은 eGovFrame을 사용하지 않는 별도 프로젝트입니다.

## 패키지

`egovframework.springai.{업무}.{계층}` 형식입니다.

| 업무 | 장 | 주요 하위 패키지 |
| --- | --- | --- |
| `environment` | 2장 | `config`, `controller`, `service` |
| `minwon` | 3~7장 | `config`, `controller`, `service`, `domain`, `prompt`, `advisor`, `rag` |
| `document` | 8~10장 | `config`, `controller`, `service`, `domain`, `prompt`, `batch`, `governance` |
| `agent` | 11~13장 | `config`, `controller`, `service`, `domain`, `auth`, `tools`, `react`, `mcp` |

뒤 장의 프로젝트에는 앞 장의 패키지도 포함되어 있습니다.

## 클래스

| 종류 | 형식 | 예 |
| --- | --- | --- |
| 컨트롤러 | `Egov{업무}Controller` | `EgovMinwonController` |
| 서비스 인터페이스 | `Egov{업무}Service` | `EgovMinwonService` |
| 서비스 구현체 | `Egov{업무}ServiceImpl` | `EgovMinwonServiceImpl` |
| 요청, 응답, 도메인 객체 | 접두사 없음 | `DocumentAnalysis`, `MinwonClassification` |
| Advisor | `{역할}Advisor` | `PiiMaskAdvisor`, `AuditLogAdvisor` |
| 도구 | `{업무}Tools` | `BudgetTools`, `HrTools` |

- 주요 서비스는 인터페이스와 Impl 클래스로 분리합니다.
- `CitedAnswerService`, `EvaluationService` 같은 보조 서비스는 코드를 줄이기 위해 단일 클래스로 작성했습니다. 보조 클래스와 필터에는 `Egov` 접두사를 붙이지 않은 경우도 있습니다.
