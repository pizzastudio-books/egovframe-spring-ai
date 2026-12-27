# egov-springai

15장 망분리 K8s 배포 차트. 앱 + Redis + pgvector + Ollama.

```bash
# dev
helm install egov ./egov-springai -f values.yaml -f values-dev.yaml
# 망분리
helm install egov ./egov-springai -f values.yaml -f values-airgap.yaml
```

`values-airgap.yaml`에 사내 레지스트리, StorageClass, NodeSelector 설정.
