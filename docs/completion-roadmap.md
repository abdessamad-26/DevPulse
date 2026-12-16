# DevPulse — completion roadmap

> Living execution plan. Checkboxes represent work implemented and verified on a candidate commit; items still awaiting a current CI/runtime check remain open.

## Candidate branch and integration

- Working branch: `completion/phase-0-baseline`
- The branch started from `ops/observability-gitops` and now includes a merge commit from `modernize/p1-quality`, reconciling the two commits that were missing from the ops line.
- Pull Request #4 targets `ops/observability-gitops`. Pull Request #3 remains the separate ops-to-default integration path. Neither PR has been merged.
- Do not create a release tag or deploy production until the current candidate has a green full CI run and the maintainer has reviewed the deployment prerequisites.

## Phase 0 — trustworthy baseline

- [x] Reconcile the candidate branch with the two commits from the default branch without force-pushing either line.
- [x] Add PostgreSQL 15/Flyway validation from an empty schema through V11 and V12, including checksum and seeded-role assertions.
- [x] Add a V12 migration for incident assignee and activity history.
- [x] Add CI validation for Prometheus rules and OpenTelemetry Collector configuration.
- [x] Add CI smoke startup for Loki, Tempo and the OpenTelemetry Collector.
- [ ] Obtain one fully green CI run, including browser E2E and all three container scans, on the latest exact candidate commit.
- [ ] Complete review of the full 36-file PR diff and confirm no generated secrets or local state are committed.

## Phase 1 — production deployment foundations

- [x] Replace mutable Kubernetes `:latest` references with versioned image tags.
- [x] Add a GHCR release workflow for version tags, multi-platform builds, SBOM/provenance metadata and CRITICAL/HIGH Trivy gating.
- [x] Add staging and production Kustomize overlays.
- [x] Add TLS Ingress examples, tier-to-tier NetworkPolicies, resource requests/limits, PodDisruptionBudgets and production HPAs.
- [x] Harden application pods with non-root users, read-only root filesystems and ephemeral `/tmp` volumes where supported.
- [x] Pin Flux staging and production reconciliation to release tags rather than a moving development branch.
- [ ] Pass Kustomize build and Kubernetes schema validation for base, staging and production overlays on the latest candidate.
- [ ] Execute the release workflow against a staging tag and verify GHCR pull permissions, image provenance and rollout.
- [ ] Configure a real external secret manager and validate secret rotation.
- [ ] Document and test PostgreSQL backup/restore and migration rollback against a disposable cluster.
- [ ] Review the current PostgreSQL application account privilege model before public production use.

## Phase 2 — operational observability

- [x] Configure backend Actuator metrics and Prometheus scraping.
- [x] Add Prometheus alert rules for backend availability, missing targets, 5xx rate, P95 latency, JVM heap and Hikari pool pressure.
- [x] Add operational runbooks for the starter alerts.
- [x] Add Loki, Tempo and the OpenTelemetry Collector to Docker Compose with persistent local volumes.
- [x] Provision Prometheus, Loki and Tempo datasources in Grafana.
- [x] Export backend traces/application logs and FastAPI request traces over OTLP.
- [ ] Add an automated assertion that an emitted trace and log can be queried from Tempo/Loki, not merely that the containers start.
- [ ] Add cluster-level metrics, logs, traces and alert routing for Kubernetes.
- [ ] Define SLIs/SLOs after collecting a representative traffic baseline.

## Phase 3 — alerting and incident workflow

- [x] Record incident creation, status changes, assignments, comments and AI analysis in a chronological activity timeline.
- [x] Add project-scoped assignment to enabled owners/developers or global administrators.
- [x] Add comment validation and authorization.
- [x] Clear the previous resolution timestamp when an incident is reopened; validate confidence scores in the 0–1 range.
- [x] Expose assignee, comments, timeline and correlated deployments in the Angular incident view.
- [ ] Add explicit alert acknowledgement, deduplication, recovery and flapping behavior end-to-end.
- [ ] Add notification delivery retries, escalation policy and delivery audit.
- [ ] Add post-incident review and exportable incident reports.

## Phase 4 — reliable AIOps

- [x] Keep the current deterministic incident analyzer and statistical z-score detector as transparent fallbacks.
- [x] Correlate incidents with deployments in the preceding 24-hour window.
- [x] Add a robust median absolute deviation (MAD) anomaly method and test contaminated, constant and insufficient histories.
- [ ] Add dependency-aware correlation and evidence-linked root-cause hypotheses.
- [ ] Keep optional LLM enrichment behind a provider interface with redaction, timeouts, cost limits and deterministic fallback.
- [ ] Add evaluation fixtures for false positives, missing data, seasonality and noisy signals.

## Phase 5 — frontend quality and accessibility

- [x] Add incident assignment, comments and activity timeline to the incident page.
- [x] Use project membership roles to determine write controls in the incident view.
- [ ] Audit loading, empty, error and permission-denied states across all major screens.
- [ ] Complete keyboard, screen-reader and responsive accessibility review.
- [ ] Add tests for critical component flows and negative browser journeys.
- [ ] Measure bundle size and browser runtime errors.

## Phase 6 — release readiness

- [x] Add a version-tagged image publishing workflow and release-pinned Flux examples.
- [x] Update README, API, operations and Kubernetes deployment documentation.
- [ ] Validate the release workflow on a staging tag; do not create `v1.0.0` until all blocking checks pass.
- [ ] Complete a security review covering authentication, authorization, rate limiting, CORS, secrets, data retention and audit logs.
- [ ] Verify dependency licenses and attribution.
- [ ] Test production deployment, database restore and rollback.
- [ ] Publish changelog/release notes and tag DevPulse 1.0 only after maintainer approval.

## Global definition of done

A task is complete only when implementation, automated tests/validators, runtime verification, security/failure-mode review and documentation all agree. A manifest, workflow or endpoint existing in Git is not by itself proof that it is production-ready.
