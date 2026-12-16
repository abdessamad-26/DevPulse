# Operations review — December 2026

This review describes the current completion candidate. It is not a production-readiness certification; the full candidate CI run and environment-specific operational drills remain release gates.

## Implemented in the candidate

- Spring Boot Actuator/Prometheus metrics, Grafana dashboards and starter alert rules for availability, missing scrape targets, 5xx rate, p95 latency, JVM heap and Hikari pool pressure.
- Docker Compose services for PostgreSQL, backend, FastAPI, frontend, Prometheus, Grafana, Loki, Tempo and the OpenTelemetry Collector. Published host ports are bound to loopback.
- Backend traces and application logs are exported over OTLP; FastAPI exports request traces. Grafana provisions Prometheus, Loki and Tempo datasources.
- CI includes backend/frontend/Python validation, browser E2E, PostgreSQL/Flyway migration checks, observability configuration/smoke checks, Kubernetes manifest validation and container scanning.
- Kubernetes Kustomize base, staging and production overlays include TLS Ingress examples, tier NetworkPolicies, resource requests/limits, production HPAs and PodDisruptionBudgets. Application workloads use hardened pod/container security contexts.
- A tag-triggered GHCR workflow builds multi-platform application images with SBOM/provenance metadata and vulnerability gating. Flux examples pin release tags.
- Incident assignment, comments and activity timeline are project-authorized and persisted. Alert webhooks currently use bounded best-effort asynchronous delivery.

## Security and operational constraints

### Candidate validation and dependency security

The move to Spring Boot 4.x is a major framework upgrade. Accept it only after the latest exact candidate commit passes backend tests, frontend build/tests, browser E2E, migration validation, Kubernetes/observability checks and all required Trivy scans. Do not suppress vulnerabilities merely to obtain a green run.

### Actuator, metrics and telemetry

Actuator metrics are unauthenticated for scraping and must remain private to the Compose/cluster network. Do not expose them through public Ingress. Compose ports are loopback-bound; verify the deployed cluster's NetworkPolicies and ingress rules independently.

OTLP endpoints in local Compose are intended for a trusted local network. For a cluster or remote collector, configure authenticated/encrypted OTLP transport and restrict network access. The current local Loki/Tempo filesystem setup is single-node evaluation infrastructure, not highly available or production-scale storage. CI readiness checks do not yet prove trace/log round-trip queryability.

### Credentials and identity

- Keep .env and all real credentials out of Git. Use unique database, JWT and Grafana credentials.
- Kubernetes manifests expect pre-created application and image-pull secrets. Use an external secret manager or encrypted secret workflow; do not commit plaintext Secret manifests.
- Keep demo mode disabled outside isolated development.
- Rotate any credential that has ever been committed or shared.
- Review PostgreSQL privilege separation: deployment instructions still call for a dedicated least-privilege application account and a safe rollout plan for existing volumes.

### Kubernetes and release

The overlays and release workflow are templates until exercised against the target cluster and GHCR packages. Before production:
- Verify DNS, TLS issuer/secrets, Ingress controller namespace and frontend CORS origin.
- Verify image-pull permissions for both namespaces and release tag/digests.
- Configure an external secret manager, rotation and least-privilege database credentials.
- Confirm NetworkPolicies match the actual CNI and namespace labels.
- Provision cluster-level metrics, logs, traces and alert routing; the Compose stack is not automatically deployed into Kubernetes.
- Test rollout, rollback and disruption behavior with the target cluster version and storage class.

PostgreSQL is a single StatefulSet replica with a PVC. A PVC is not a backup. Configure scheduled encrypted backups, retention and restore drills into a separate namespace or cluster before production use.

### Alert delivery and incident response

Alert webhook delivery is bounded and best-effort. The current implementation does not provide a persistent outbox, durable retries, escalation policy or delivery audit. Do not treat webhook delivery as a guaranteed paging system. Add acknowledgement/deduplication/recovery semantics and durable notification delivery before relying on it for on-call response.

### Performance and service objectives

Prometheus alert thresholds are starter values, not agreed SLOs. Establish SLIs/SLOs from representative traffic. Load-test API and ingestion endpoints, review database indexes and connection-pool sizing, and validate retention/storage capacity before scaling replicas.

## Verification

The CI workflow is the authoritative automated evidence for the exact commit it tests. A successful GitHub file update is not evidence that Docker Desktop, a Kubernetes cluster, a GHCR release or a backup/restore drill has been executed.

For local Compose verification, configure .env from .env.example with unique values, then run:

    docker compose config --quiet
    docker compose up --build -d --wait --wait-timeout 300
    docker compose ps
    curl -fsS http://localhost:8080/actuator/health
    curl -fsS http://localhost:9090/-/healthy
    curl -fsS http://localhost:3001/api/health
    curl -fsS http://localhost:3100/ready
    curl -fsS http://localhost:3200/ready

Run the browser suite from frontend/ with dependencies and Playwright Chromium installed:

    npm ci
    npx playwright install chromium
    npm run test:e2e

## Remaining release blockers

See completion-roadmap.md. At minimum, the current full CI run must pass; a staging release and cluster rollout must be exercised; secret rotation, PostgreSQL backup/restore and rollback must be tested; the security/authorization review and license review must be completed; and the maintainer must approve the v1.0 release. No production deployment or release tag is implied by this review.
