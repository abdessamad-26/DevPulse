# DevPulse — completion roadmap

> Living execution plan. This document distinguishes implemented foundations from work that is still required. A checkbox is only complete when the implementation exists on the target branch and the relevant automated or manual verification has passed.

## Working branch and baseline

- Working branch: `completion/phase-0-baseline`
- Starting point: `ops/observability-gitops`
- Intended integration target: `modernize/p1-quality` (repository default branch)
- Important: the starting branch is divergent from the default branch. It is 50 commits ahead and 2 commits behind at the time this plan was created. Reconcile and review those two default-branch commits before proposing a merge; do not force-push or overwrite either line of work.
- The repository already has a Docker Compose stack, Prometheus/Grafana starter observability, a CI workflow with backend/frontend/Python/browser-E2E/container-scan jobs, and starter Kubernetes/Flux manifests. These are foundations, not proof of production readiness.

## Phase 0 — establish a trustworthy baseline

- [ ] Reconcile the branch with the latest default branch and inspect the complete diff.
- [ ] Run the full CI-equivalent test suite on the exact candidate commit.
- [ ] Confirm PostgreSQL + Flyway migrations from an empty database and from the previous schema version.
- [ ] Start the full Compose stack and verify every health check, Prometheus scrape, Grafana dashboard and browser E2E flow.
- [ ] Record current dependency and container vulnerabilities without suppressing findings merely to make CI green.
- [ ] Update README, audit, release checklist and operations docs so they describe the same implementation state.

Acceptance: a clean CI run on the candidate commit, documented local-stack verification, no unexplained test failures, and a reviewed branch diff.

## Phase 1 — production deployment foundations

- [ ] Replace mutable `:latest` Kubernetes image references with immutable version/SHA tags.
- [ ] Add a least-privilege GitHub Actions workflow to build and publish backend, frontend and AI-service images to GHCR.
- [ ] Validate manifests with Kustomize and a Kubernetes schema validator in CI.
- [ ] Add environment overlays (at minimum staging and production) rather than deploying one generic base directly.
- [ ] Add Ingress/Gateway with TLS, exact CORS origins, NetworkPolicies, resource requests/limits and PodDisruptionBudgets where appropriate.
- [ ] Move cluster secrets to an external secret-management workflow; never commit secret values.
- [ ] Document PostgreSQL backup, restore and migration/rollback procedures, then test a restore.
- [ ] Configure Flux to track a reviewed release ref, not a development branch.

Acceptance: repeatable deployment to a disposable/staging cluster, health checks passing, secrets externalized, and a successful database restore drill.

## Phase 2 — operational observability

- [x] Backend Actuator metrics and Prometheus scrape configuration in the Compose stack.
- [x] Grafana datasource provisioning and initial backend dashboard.
- [ ] Add actionable Prometheus alert rules for availability, sustained 5xx errors, latency, JVM pressure, database health and missing scrape targets.
- [ ] Add centralized log collection with Loki (or a clearly documented alternative), structured correlation IDs and retention limits.
- [ ] Add OpenTelemetry traces across frontend/API/AI-service boundaries where supported.
- [ ] Add Kubernetes scrape targets, dashboards and alert routing; Compose-only monitoring is not sufficient for cluster operations.
- [ ] Define initial SLIs/SLOs from measured behavior; do not invent targets without a baseline.

Acceptance: a simulated failure is visible in metrics/logs/traces and triggers a tested alert with useful runbook instructions.

## Phase 3 — alerting and incident workflow

- [ ] Review alert evaluation semantics, including duration/window behavior, deduplication, recovery and flapping.
- [ ] Add explicit alert lifecycle and acknowledgement/resolution behavior.
- [ ] Add incident assignment, comments/timeline, severity, status transitions and audit history.
- [ ] Add notification delivery, retry policy and escalation rules with safe secret handling.
- [ ] Add post-incident review and exportable incident reports.

Acceptance: an end-to-end test covers metric ingestion → alert firing → incident creation → acknowledgement/assignment → resolution → audit trail.

## Phase 4 — reliable AIOps

- [ ] Improve anomaly detection with tested rolling baselines and seasonality-aware options; retain the statistical baseline as a transparent fallback.
- [ ] Correlate alerts with deployments, service dependencies and relevant log/metric context.
- [ ] Return explainable root-cause hypotheses with evidence and confidence, not unsupported certainty.
- [ ] Keep any optional LLM integration behind a provider interface, with timeouts, redaction, cost limits and deterministic fallback.
- [ ] Add representative fixtures and tests for false positives, missing data and noisy signals.

Acceptance: reproducible evaluation fixtures, explainable outputs, graceful fallback when AI dependencies are unavailable, and no secrets/PII in prompts or logs.

## Phase 5 — frontend quality and accessibility

- [ ] Verify every major screen has loading, empty, error and permission-denied states.
- [ ] Improve responsive behavior for mobile/tablet and keyboard/screen-reader accessibility.
- [ ] Add realtime updates only where they materially improve workflows; use bounded reconnect/backoff behavior.
- [ ] Add component tests for critical flows and expand browser E2E beyond the happy-path demo.
- [ ] Check bundle size, runtime errors and browser compatibility.

Acceptance: critical user journeys work at desktop and mobile widths, keyboard navigation is usable, and automated tests cover both success and failure paths.

## Phase 6 — release readiness

- [ ] Add a versioned release process, changelog discipline and rollback instructions.
- [ ] Publish architecture, API, integrations, operations, threat model and backup/restore documentation.
- [ ] Verify license notices and dependency attribution.
- [ ] Complete a security review covering authentication, authorization, rate limiting, CORS, secrets, data retention and audit logs.
- [ ] Tag a release only after all blocking acceptance criteria are met.

Acceptance: reproducible release artifact, green CI, security review signed off by the maintainer, tested deployment and rollback, and documentation matching the released code.

## Global definition of done

A task is not complete because a file or manifest was added. It is complete only when:
1. implementation is present on the candidate branch;
2. automated tests or validators cover the behavior;
3. the relevant integration/runtime check has passed (or the limitation is explicitly recorded);
4. security, failure modes and rollback have been considered;
5. documentation matches actual behavior;
6. CI is green on the exact commit.

## Immediate next actions

1. Reconcile `ops/observability-gitops` with the default branch without losing either branch's commits.
2. Run and fix the full CI suite on the reconciled candidate.
3. Validate the existing Kubernetes manifests and add the missing image-publishing and deployment security foundations.
