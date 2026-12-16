# Kubernetes and GitOps deployment

The repository provides Kustomize base manifests plus staging and production overlays. A tagged release workflow publishes the three application images to GHCR; Flux tracks immutable version tags rather than a moving development branch.

## Prerequisites

- Kubernetes 1.30+ with a default StorageClass.
- An NGINX Ingress Controller installed in the `ingress-nginx` namespace.
- cert-manager or manually provisioned TLS secrets (`devpulse-staging-tls` and `devpulse-tls`).
- Metrics Server for production HPAs.
- Flux CD installed if you want GitOps reconciliation.
- kubectl and Kustomize (built into modern kubectl).

## Publish versioned images

The `.github/workflows/release.yml` workflow builds multi-platform backend, AI-service and frontend images when a Git tag beginning with `v` is pushed. It publishes both the version tag and a commit-SHA tag to GHCR, generates SBOM/provenance metadata, and fails on unfixed CRITICAL/HIGH image findings.

- Staging release candidate: push tag `v1.0.0-rc.1`.
- Production release: push tag `v1.0.0`.

GHCR packages are private by default. Either make the three packages public or create a read-only pull token and the `ghcr-pull` secret in each target namespace before deploying:

```sh
kubectl create namespace devpulse-staging
kubectl -n devpulse-staging create secret docker-registry ghcr-pull \
  --docker-server=ghcr.io --docker-username='<GHCR_USER>' --docker-password='<READ_ONLY_GHCR_TOKEN>'

kubectl create namespace devpulse
kubectl -n devpulse create secret docker-registry ghcr-pull \
  --docker-server=ghcr.io --docker-username='<GHCR_USER>' --docker-password='<READ_ONLY_GHCR_TOKEN>'
```

## Create application secrets

Never commit credentials to Git. Create the required secret in both namespaces:

```sh
kubectl -n devpulse-staging create secret generic devpulse-secrets \
  --from-literal=DB_PASSWORD='<LONG_RANDOM_DB_PASSWORD>' \
  --from-literal=JWT_SECRET='<RANDOM_SECRET_AT_LEAST_32_CHARACTERS>'

kubectl -n devpulse create secret generic devpulse-secrets \
  --from-literal=DB_PASSWORD='<LONG_RANDOM_DB_PASSWORD>' \
  --from-literal=JWT_SECRET='<RANDOM_SECRET_AT_LEAST_32_CHARACTERS>'
```

Use a secret manager such as External Secrets, Sealed Secrets or SOPS for durable operations rather than storing plaintext credentials in shell history. The current manifest uses the database application account configured in `devpulse-config`; review database privilege separation before a public production deployment.

## Deploy staging and production

After pushing `v1.0.0-rc.1` and creating the staging secrets/TLS secret:

```sh
kubectl apply -k deploy/k8s/overlays/staging
kubectl -n devpulse-staging get pods,services,pvc,ingress
```

After reviewing staging, pushing `v1.0.0`, and creating the production secrets/TLS secret:

```sh
kubectl apply -k deploy/k8s/overlays/production
kubectl -n devpulse get pods,services,pvc,ingress,hpa,pdb
```

The staging and production overlays pin image tags to the corresponding Git release tag. The production overlay uses multiple stateless replicas, CPU-based HPAs, disruption budgets and TLS ingress. HPA requires Metrics Server; TLS requires the referenced secret to exist.

## Enable Flux GitOps

After the corresponding release tag exists and Flux controllers are installed:

```sh
kubectl apply -f deploy/flux/staging.yaml
kubectl apply -f deploy/flux/gitrepository.yaml
flux get sources git -n flux-system
flux get kustomizations -n flux-system
```

The staging source tracks `v1.0.0-rc.1`; production tracks `v1.0.0`. The Flux Kustomizations reconcile the matching overlays and do not create application secrets or TLS secrets.

## Network and security

- NetworkPolicies allow ingress-controller traffic to the frontend, frontend-to-backend, backend-to-AI-service and backend-to-PostgreSQL. If your ingress controller is not in `ingress-nginx`, adjust the namespace selector.
- Backend, AI service, frontend and PostgreSQL run with non-root/security contexts; application containers use read-only root filesystems and ephemeral `/tmp` volumes.
- Kubernetes manifests leave OpenTelemetry export disabled until a cluster collector endpoint and secure OTLP transport are deployed. The Docker Compose observability stack is a local development/evaluation environment.
- Actuator endpoints are used for probes and are not exposed through the public Ingress.

## Operational limitations

- PostgreSQL remains a single StatefulSet replica with a PVC. A PVC is not a backup; configure scheduled encrypted backups and regularly test restore into a separate namespace/cluster before production use.
- PostgreSQL privilege separation (separate non-superuser application account) still needs a dedicated rollout/migration plan for existing volumes.
- The local Loki/Tempo/Prometheus/Grafana stack is not automatically deployed into Kubernetes; cluster-level metrics, logs, traces and Alertmanager routing still need to be provisioned.
- Review storage class, capacity, backup retention, ingress rate limits, DNS, TLS renewal, resource requests/limits and external egress requirements for the actual cluster.
