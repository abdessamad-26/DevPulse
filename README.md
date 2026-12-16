# DevPulse

DevPulse is a local-first observability and incident-management application. It combines an Angular web UI, a Spring Boot API backed by PostgreSQL, and a small FastAPI service for incident analysis and statistical anomaly detection.

## Current scope

- User registration and login with JWT access and refresh tokens.
- Project-scoped services, incidents, deployments, alerts, metrics, and logs.
- Incident assignment, comments, status-change history, and AI-analysis activity timeline.
- Deterministic incident analysis and z-score anomaly detection.
- A demo account and seed data, enabled only when `DEMO_MODE=true`.
- Self-service profile/password changes and global user administration for `ADMIN` users.
- Docker Compose development stack with PostgreSQL, backend, AI service, frontend, Prometheus, Grafana, Loki, Tempo, and the OpenTelemetry Collector.

The project is under active development. The backend includes project membership, project-scoped ingestion keys, server-side refresh-token rotation/revocation, paged audit-log APIs, and duration-aware alert evaluation. Live infrastructure chaos experiments are not implemented. The local Compose stack provisions Prometheus/Grafana, Loki for backend application logs, Tempo for distributed traces, and an OTLP Collector. These single-node filesystem-backed services are development/evaluation infrastructure, not a production-scale monitoring deployment. See [docs/api.md](docs/api.md) and [docs/operations.md](docs/operations.md) for current behavior and limitations.

## Architecture

| Component | Technology | Local address |
| --- | --- | --- |
| Frontend | Angular | http://localhost:3000 |
| Backend API | Java 25 LTS, Spring Boot, Spring Security, JPA, Flyway | http://localhost:8080 |
| AI service | Python 3.11, FastAPI | http://localhost:8000 |
| Database | PostgreSQL 15 | localhost:5432 (bound to loopback) |
| Metrics | Prometheus | http://localhost:9090 |
| Dashboards | Grafana | http://localhost:3001 |
| Logs | Loki | http://localhost:3100 (bound to loopback) |
| Traces | Tempo | http://localhost:3200 (bound to loopback) |
| Telemetry gateway | OpenTelemetry Collector (OTLP) | localhost:4317 / localhost:4318 (bound to loopback) |

The main source directories are `frontend/`, `backend/`, and `ai-service/`. Compose and local-development scripts are at the repository root and in `scripts/`.

## Deployment and release

- Version-tagged multi-platform images are built and published to GHCR by [`.github/workflows/release.yml`](.github/workflows/release.yml).
- Kubernetes Kustomize base, staging and production overlays are in [`deploy/k8s`](deploy/k8s); Flux release-pinned reconciliation examples are in [`deploy/flux`](deploy/flux).
- The deployment guide documents GHCR pull secrets, TLS, NetworkPolicies, autoscaling and the remaining production prerequisites: [`deploy/README.md`](deploy/README.md).

## Run locally with Docker

Prerequisites: Docker Desktop with the Compose plugin.

On Windows PowerShell:

```powershell
.\scripts\dev.ps1
```

The script creates a git-ignored `.env` with a random JWT signing secret on first use, enables demo mode for that local setup, then builds and starts the Compose services. It does not overwrite an existing `.env`.

On macOS or Linux:

```sh
cp .env.example .env
```

Edit `.env` and set a strong, unique `DB_PASSWORD` and `JWT_SECRET` (at least 32 characters), and set GRAFANA_ADMIN_PASSWORD to a strong, unique value, then run:

```sh
docker compose up --build -d --wait --wait-timeout 300
docker compose ps
```

Grafana is available at http://localhost:3001 and Prometheus at http://localhost:9090. Grafana's default username is admin; use the password from your private .env file. The provisioned dashboard is in the DevPulse folder. Loki, Tempo, and OTLP receiver ports are also bound to loopback only. Backend and FastAPI traces are sent to Tempo; backend application log records are sent to Loki. See [docs/operations.md](docs/operations.md) for Grafana Explore workflows and security caveats.

Compose uses the Spring `prod` profile with PostgreSQL and Flyway migrations by default. Override `SPRING_PROFILES_ACTIVE` only when you intentionally want another profile. Health status is visible with `docker compose ps`.

When demo mode is enabled, use `demo@devpulse.local` / `DemoPass123!`. These are public demo credentials: do not enable demo mode on an internet-accessible deployment.

For a guided walkthrough, see [docs/demo.md](docs/demo.md). It shows how to
create an alert from a synthetic metric and analyze a sample incident. The
analysis is deterministic and runs locally; it does not call a hosted AI model.

To stop the services without deleting database data:

```sh
docker compose down
```

`docker compose down -v` also deletes the PostgreSQL volume and all local database data.

## Run checks

Backend:

```sh
cd backend
mvn -B clean test
```

Frontend (Node.js 24.15.0 or later supported by Angular CLI 22):

```sh
cd frontend
npm ci
npm test -- --watch=false
npm run build
```

Browser demo flow (start the Docker stack first):

```sh
cd frontend
npx playwright install chromium
npm run test:e2e
```

The browser test creates a sample alert rule, metric, and incident in the
selected local project. It uses synthetic data. CI runs this flow against a
separate disposable Compose stack.

AI service:

```sh
cd ai-service
python -m pip install -r requirements-dev.txt
python -m pytest
```

The Python reference sender also has standard-library unit tests:

```sh
python -m unittest discover -s examples/python -v
```

The GitHub Actions workflow runs these checks, builds the container images,
and scans the images for fixable HIGH and CRITICAL vulnerabilities with Trivy.

## Configuration and security

- Start from [.env.example](.env.example); keep `.env` private and never commit it.
- Generate a strong JWT signing secret. The Windows startup script does this automatically when it creates `.env`.
- Use `DEMO_MODE=false` outside a local demo environment.
- The `prod` Spring profile requires PostgreSQL connection settings, runs and validates Flyway migrations, and uses Hibernate schema validation instead of schema updates.
- Actuator exposes health, info, and metrics endpoints. Do not expose management endpoints publicly without an appropriate access and network policy.

## Documentation

- [docs/api.md](docs/api.md): implemented HTTP endpoints, request examples, authorization, and known API limitations.
- [docs/demo.md](docs/demo.md): local walkthrough of the product's alert-to-incident flow.
- [docs/integrations.md](docs/integrations.md): Python example for sending project-scoped metrics and logs.
- [docs/architecture.md](docs/architecture.md): architecture and design notes.
- [docs/operations-review.md](docs/operations-review.md): operational security, performance and deployment limitations.
- [docs/operations.md](docs/operations.md): Prometheus runbooks, Loki/Tempo access, and telemetry operations.
- [docs/completion-roadmap.md](docs/completion-roadmap.md): tracked work toward DevPulse 1.0.
- [CONTRIBUTING.md](CONTRIBUTING.md): contribution guidance.

## License

DevPulse is licensed under the Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
