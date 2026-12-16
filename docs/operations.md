# DevPulse operations runbook

This runbook covers the starter Prometheus alerts shipped with the Docker Compose observability stack. The Prometheus configuration and referenced alert rules are validated in CI with promtool. It is not a substitute for an on-call policy or a production SLO. Tune thresholds only after measuring normal traffic.

## First response

1. Open Prometheus at `http://localhost:9090` and inspect **Status → Targets**.
2. Open **Alerts** and identify the firing rule and its duration.
3. Open Grafana at `http://localhost:3001` and inspect the backend overview dashboard.
4. Search centralized application logs in Grafana → Explore → Loki (datasource `loki`); use `docker compose logs --since=15m backend postgres ai-service` if Loki is unavailable.
5. Inspect a request trace in Grafana → Explore → Tempo (datasource `tempo`) and follow its trace ID into Loki when available.
6. Record the start time, affected project/service, recent deployments and any remediation.
7. Prefer reversible mitigations. Do not delete database volumes, disable authentication, or expose Actuator endpoints publicly as a troubleshooting shortcut.

## DevPulseBackendTargetDown

**Meaning:** Prometheus cannot scrape `backend:8080/actuator/prometheus`.

- Check `docker compose ps` and `docker compose logs --since=15m backend`.
- Check backend health at `http://localhost:8080/actuator/health`.
- Confirm the backend is healthy and attached to the Compose network.
- If the backend is restarting, inspect the first startup exception before restarting it again.
- If the backend is healthy but the target is down, verify the scrape target and Actuator exposure configuration.

## DevPulseBackendScrapeMissing

**Meaning:** Prometheus has no series for the backend scrape target. This differs from a target that exists but is returning scrape failures.

- Check Prometheus **Status → Targets** and the active scrape configuration.
- Confirm the backend service name and port are reachable from the Compose network.
- Check whether a configuration change removed or renamed the target.

## DevPulseBackendHigh5xxRate

**Meaning:** More than 5% of non-Actuator HTTP requests returned 5xx for five minutes, with a minimum traffic floor to avoid noisy low-volume alerts.

- Inspect backend logs around the alert start time.
- Check database connectivity and Flyway startup/migration errors.
- Check whether a recent deployment or configuration change correlates with the increase.
- Compare affected endpoints and dependencies before rolling back.
- Treat the 5% threshold as an initial operational default; tune it using observed traffic and service criticality.

## DevPulseBackendHighP95Latency

**Meaning:** The p95 latency of non-Actuator HTTP requests exceeded one second for ten minutes.

- Inspect request volume and endpoint-level latency in Prometheus/Grafana.
- Check database query latency, connection pool pressure, JVM heap and garbage collection.
- Check the AI service and other synchronous downstream dependencies.
- Avoid increasing timeouts as the only mitigation; identify the saturated dependency.

## DevPulseJvmHeapUsageHigh

**Meaning:** JVM heap use remained above 85% for ten minutes.

- Inspect `jvm_memory_used_bytes`, `jvm_memory_max_bytes` and GC metrics.
- Check whether traffic or a recent code path caused increased allocation.
- Review container memory limits before changing JVM heap settings.
- Capture a heap dump only through an approved, access-controlled diagnostic process; heap dumps can contain sensitive data.

## Database connection pool alerts

**DevPulseDatabaseConnectionPoolPending** means application requests have waited for a JDBC connection. **DevPulseDatabaseConnectionPoolSaturated** means active connections remained above 90% of the configured pool maximum.

- Inspect `hikaricp_connections_active`, `hikaricp_connections_idle`, `hikaricp_connections_pending` and `hikaricp_connections_max`.
- Check slow queries, transaction duration and connection leaks before increasing pool size.
- Confirm PostgreSQL is healthy and has capacity for connections from all application replicas.
- Pool metrics indicate pressure seen by the backend; they are not a substitute for direct PostgreSQL server monitoring.

## Database migration and recovery precautions

- Production profile uses PostgreSQL, Flyway migrations and Hibernate schema validation.
- Never edit a migration that has already been applied in a shared environment; add a new versioned migration.
- Back up PostgreSQL before a production migration.
- Before applying V11, check for email addresses that differ only by case:
  `SELECT lower(email), count(*) FROM users GROUP BY lower(email) HAVING count(*) > 1;`
- If that query returns rows, resolve the duplicate accounts with the account owners and preserve the required audit/account history before applying V11. Do not delete accounts automatically as part of a migration.
- Test restore procedures in a separate environment. A PVC or Docker volume alone is not a backup.
- Do not use `docker compose down --volumes` against an environment containing data you need to retain.

## Loki, Tempo and OpenTelemetry

The Docker Compose stack runs Loki for log storage, Tempo for trace storage, and the OpenTelemetry Collector as the OTLP gateway. The backend exports traces and application log records over OTLP when `OTEL_ENABLED=true`. The collector forwards traces to Tempo and logs to Loki. Grafana provisions both datasources automatically.

- Grafana: `http://localhost:3001`
- Loki readiness: `http://localhost:3100/ready`
- Tempo readiness: `http://localhost:3200/ready`
- OTLP/gRPC receiver: `localhost:4317`
- OTLP/HTTP receiver: `localhost:4318`

For a local Compose environment, sampling defaults to 10% to limit overhead; adjust `OTEL_TRACES_SAMPLING_PROBABILITY` for controlled testing. Do not expose the OTLP receiver, Loki, or Tempo ports publicly without authentication, TLS and network restrictions. The local single-node filesystem configurations are for development and evaluation, not horizontally scalable production storage.

## Current limitations

- The alert rules are starter thresholds, not agreed SLOs.
- Alertmanager routing, paging integrations and notification ownership are not configured here.
- Prometheus scrapes the backend only; cluster-level Kubernetes monitoring is a separate task.
- Backend application logs and traces, plus FastAPI request traces, are exported over OTLP. Arbitrary host/container stdout is not scraped by this stack; use the container runtime logs as a fallback.
