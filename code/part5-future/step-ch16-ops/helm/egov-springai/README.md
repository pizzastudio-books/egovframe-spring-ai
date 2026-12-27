# egov-springai

15장 망분리 쿠버네티스 배포 차트입니다. 앱, Redis, pgvector, Ollama를 설치합니다.

```bash
# dev
helm install egov ./egov-springai -f values.yaml -f values-dev.yaml
# 망분리
helm install egov ./egov-springai -f values.yaml -f values-airgap.yaml
```

`values-airgap.yaml`에서 사내 레지스트리, StorageClass, NodeSelector를 설정합니다.

Ollama 복제본 2개가 모델 PVC 하나를 함께 사용하므로 `ReadWriteMany`를 지원하는 StorageClass를 `ollama.storageClass`에 지정합니다. `ReadWriteOnce`만 지원하면 `ollama.replicas`를 1로, `ollama.accessMode`를 `ReadWriteOnce`로 바꿉니다.
