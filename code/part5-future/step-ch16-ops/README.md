# step-ch16-ops

16장 운영 설정 파일입니다. 15장의 Helm 차트도 이 폴더에 있습니다.

```
compose/    docker-compose.prod.yml, .env.example
prometheus/ prometheus.yml, alerts.yml
grafana/    dashboards/(3), provisioning/
helm/       egov-springai/ (15장 배포 차트)
```

```bash
cd compose && cp .env.example .env
docker compose -f docker-compose.prod.yml up -d
```

- 앱 메트릭: /actuator/prometheus
- Prometheus: :9090, Grafana: :3000
