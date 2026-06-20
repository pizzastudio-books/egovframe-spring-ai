# step-ch16-ops

16장 운영 자산.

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
- Prometheus: :9090 · Grafana: :3000
