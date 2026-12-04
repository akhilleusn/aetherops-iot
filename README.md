<!-- Badges -->
<p align="center">
  <img src="https://img.shields.io/badge/Java-17-ED8B00?style=flat-square&logo=openjdk&logoColor=white" alt="Java 17"/>
  <img src="https://img.shields.io/badge/Spring_Boot-3.4.1-6DB33F?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot 3.4.1"/>
  <img src="https://img.shields.io/badge/PostgreSQL-17-4169E1?style=flat-square&logo=postgresql&logoColor=white" alt="PostgreSQL"/>
  <img src="https://img.shields.io/badge/Redis-7-DC382D?style=flat-square&logo=redis&logoColor=white" alt="Redis"/>
  <img src="https://img.shields.io/badge/Docker-ready-2496ED?style=flat-square&logo=docker&logoColor=white" alt="Docker"/>
  <img src="https://img.shields.io/badge/Kubernetes-manifests-326CE5?style=flat-square&logo=kubernetes&logoColor=white" alt="Kubernetes"/>
  <img src="https://img.shields.io/badge/License-MIT-yellow?style=flat-square" alt="License MIT"/>
  <img src="https://img.shields.io/badge/Tests-passing-brightgreen?style=flat-square&logo=checkmarx&logoColor=white" alt="Tests passing"/>
</p>

<h1 align="center">AetherOps</h1>

<p align="center">
  AetherOps turns backend failures into evidence-backed AI investigations — with confidence scores, explicit unknowns, and safe runbooks. Built for Spring Boot teams.
</p>

<!-- TODO: add a screenshot of the live landing page here, e.g.
![AetherOps landing page](docs/screenshot.png) -->


---

## AetherOps Industrial: IoT & Cloud Computing course project

AetherOps Industrial extends AetherOps with predictive maintenance for small factories. Machines stream sensor data over MQTT. When a machine leaves its safe operating range, AetherOps opens an incident, pages the on-call engineer, runs AI root cause analysis and sends a protective command back to the machine.

### Business outline

**Problem.** Small and mid-sized factories run presses, pumps and motors without a monitoring team. A bearing that overheats usually gets noticed only after the machine breaks. Unplanned downtime, repairs and missed orders cost far more than the part that failed.

**Solution.** A small sensor device on each machine reports temperature, vibration and RPM every few seconds. AetherOps Industrial compares every reading with limits the plant manager sets per machine. If a limit is crossed, the machine is slowed down or stopped automatically, and the right engineer is paged with the evidence already collected.

**Customers.** Factories with 5 to 500 machines that cannot justify a full SCADA/MES rollout but need alerts, an audit trail and remote control today.

**Revenue model.** Monthly subscription per connected machine, on top of the existing AetherOps plans for incident management and AI analysis.

### Use cases

![Use case diagram](docs/iot/images/use-cases.png)

### User stories

- As a **plant manager**, I want to register each machine with its own temperature, vibration and RPM limits so that alerts match how that machine is actually meant to run.
- As an **on-call maintenance engineer**, I want to be paged as soon as a machine overheats so that I can react before it breaks.
- As an **on-call maintenance engineer**, I want an overheating machine to slow down or stop automatically so that damage is limited even before I arrive.
- As a **plant manager**, I want to send a command to a machine remotely so that I can stop or resume it without walking to the production hall.
- As a **reliability engineer**, I want the full telemetry history stored in the cloud so that I can analyse trends and plan maintenance before failures happen.
- As a **plant manager**, I want each incident to resolve automatically when readings return to normal so that the incident list shows only real, open problems.
- As a **developer**, I want a documented REST API and a Postman collection so that I can integrate machines and dashboards quickly.

### Architecture

Full C4 diagrams (context and container level) and the data flow for an overheating event are in [docs/iot/architecture-c4.md](docs/iot/architecture-c4.md). The cost estimate is in [docs/iot/cost-estimate.md](docs/iot/cost-estimate.md).

| Part | Technology | Where |
|---|---|---|
| IoT device | Java device simulator (Eclipse Paho) | `device-simulator/` |
| MQTT broker | EMQX 6 in Docker, username/password auth | Compute Engine VM `emqx-broker` |
| Backend + REST API | Spring Boot 3, Java 17 | `src/main/java/com/aetherops/iot/` |
| Hot storage | PostgreSQL (tables `iot_devices`, `iot_telemetry`, `iot_device_commands`) | Cloud SQL |
| Cold storage | Batched JSON Lines files | Cloud Storage bucket |
| API tests | Postman collection | `postman/` |

MQTT topics:

| Topic | Direction | Payload |
|---|---|---|
| `factory/{deviceKey}/telemetry` | device → cloud | `{"deviceId","temperature","vibration","rpm","timestamp"}` |
| `factory/{deviceKey}/commands` | cloud → device | `{"commandId","command","reason","issuedAt"}`, command is `REDUCE_SPEED`, `SHUTDOWN` or `RESUME` |

Rules: a reading above a limit opens a HIGH incident and sends `REDUCE_SPEED`. A reading at 120% of a limit or more makes it CRITICAL and sends `SHUTDOWN`. Commands are sent at most once every 30 seconds per machine. When every reading is back within limits, the incident resolves and the machine gets `RESUME`.

### Installation

Prerequisites: Java 17, Maven 3.9+, Docker, an MQTT broker (EMQX), and a Google Cloud project if you want the Cloud Storage archive.

**1. MQTT broker (EMQX on Google Cloud)**

```bash
gcloud compute instances create emqx-broker --zone=europe-central2-a --machine-type=e2-small --image-family=debian-12 --image-project=debian-cloud --tags=mqtt
gcloud compute firewall-rules create allow-mqtt --allow=tcp:1883,tcp:18083 --target-tags=mqtt
gcloud compute ssh emqx-broker --zone=europe-central2-a --command="sudo apt-get update && sudo apt-get install -y docker.io && sudo docker run -d --name emqx --restart unless-stopped -p 1883:1883 -p 18083:18083 -v emqx-data:/opt/emqx/data emqx/emqx:latest"
```

Then open `http://<broker-ip>:18083`, change the default dashboard password, and under **Access Control → Authentication** add the built-in database authenticator with a user for the devices and the backend.

**2. Cloud Storage bucket (optional)**

```bash
gcloud storage buckets create gs://<your-bucket> --location=europe-central2
```

**3. Environment variables**

Copy `.env.example` to `.env` and set:

```
APP_MQTT_ENABLED=true
APP_MQTT_HOST=<broker-ip>
APP_MQTT_PORT=1883
APP_MQTT_USERNAME=<mqtt-user>
APP_MQTT_PASSWORD=<mqtt-password>
APP_IOT_ARCHIVE_ENABLED=true
APP_IOT_ARCHIVE_BUCKET=<your-bucket>
```

For the archive, the backend uses Google Application Default Credentials: on Cloud Run that is the service account, locally run `gcloud auth application-default login`.

### Running the whole project

```bash
docker-compose up -d
mvn spring-boot:run
```

In Postman, import `postman/aetherops-industrial.postman_collection.json`, set `email` and `password`, and run **Login** then **Register device** (registers `press-01`).

Start the device simulator in a second terminal:

```bash
cd device-simulator
mvn -q package
APP_MQTT_HOST=<broker-ip> APP_MQTT_USERNAME=<mqtt-user> APP_MQTT_PASSWORD=<mqtt-password> java -jar target/device-simulator.jar
```

What you will see:

1. About 30 seconds of normal readings (70 °C, 1500 RPM).
2. An injected bearing fault makes the temperature climb. Above 90 °C the backend opens a HIGH incident and the simulator prints `Command received: REDUCE_SPEED`.
3. The temperature keeps rising more slowly. At 108 °C the incident becomes CRITICAL and the simulator receives `SHUTDOWN`.
4. The machine cools down. Once it is back within limits, the incident resolves and the simulator receives `RESUME`.

Use **Telemetry history**, **Command history** and **Incidents opened by machines** in Postman to show each step. Simulator settings: `SIM_DEVICE_ID` (default `press-01`), `SIM_INTERVAL_SECONDS` (default 2), `SIM_FAULT_AFTER_SECONDS` (default 30, `-1` disables the fault), `SIM_FAULT_REPEAT` (default true).

### Deploying the backend to Cloud Run

The MQTT subscription runs inside the backend process, so Cloud Run must keep one instance running with CPU always allocated:

```bash
gcloud run services update aetherops --region=europe-central2 --min-instances=1 --no-cpu-throttling --update-env-vars=APP_MQTT_ENABLED=true,APP_MQTT_HOST=<broker-ip>,APP_MQTT_USERNAME=<mqtt-user>,APP_IOT_ARCHIVE_ENABLED=true,APP_IOT_ARCHIVE_BUCKET=<your-bucket>
```

Store `APP_MQTT_PASSWORD` in Secret Manager and attach it with `--update-secrets`.

---

## Live Demo

**[https://aetheropsai.com/landing.html](https://aetheropsai.com/landing.html)**

---

## Architecture

```mermaid
flowchart TD
    Client["Client"]
    LB["HTTPS Load Balancer"]

    subgraph app["Cloud Run: aetherops"]
        GW["API Gateway Filter"]
        Core["Application Core"]
        Metrics["/actuator/prometheus"]
    end

    Secrets[("Secret Manager")]
    PG[("Cloud SQL\nPostgreSQL")]
    Redis[("Memorystore\nRedis")]
    AI["AI Provider\n(mock / Anthropic)"]

    subgraph localonly["Local docker-compose only"]
        Topic["Kafka"]
        ZipkinLocal["Zipkin"]
    end

    Client -->|HTTPS| LB
    LB --> GW
    GW --> Core
    Secrets -.->|secrets at startup| app
    Core -->|JDBC| PG
    Core -->|Lettuce| Redis
    Core -->|HTTP| AI
    Core -.-> Topic
    Core -.-> ZipkinLocal
    Core --> Metrics

    style app fill:#1a1a2e,stroke:#6DB33F,color:#fff
    style localonly fill:#2e1a1a,stroke:#a33,color:#fff,stroke-dasharray: 5 5
```

The live deployment sits behind an external HTTPS Load Balancer (Serverless NEG + managed SSL cert, fronting `aetheropsai.com`) in front of Cloud Run, backed by Cloud SQL for PostgreSQL, Memorystore for Redis, and Secret Manager for every credential (JWT secret, encryption keys, DB password) — not the docker-compose stack shown in [Getting Started](#getting-started). The API Gateway filter handles auth, tenant resolution, and rate limiting (see [Architecture Patterns](#architecture-patterns)); the AI Provider call goes through a circuit breaker, retry, and bulkhead (see [Resilience](#resilience)). Kafka and Zipkin (dashed, above) exist as real, wired-in code and run in the local docker-compose environment, but neither is configured in production:

- **Kafka** — `incident.created` publishing, the Outbox relay, and the DLQ are real code paths, but they aren't gated behind a check for a reachable broker. Without `spring.kafka.bootstrap-servers` pointed at a real cluster, these calls run unconditionally against the Spring Boot default (`localhost:9092`) and don't deliver anything in production.
- **Zipkin** — trace export behaves the same way: without `ZIPKIN_ENDPOINT` set, spans are shipped unconditionally to the default `http://localhost:9411/api/v2/spans`, which doesn't exist in production, so they're silently dropped.
- **Prometheus** — `/actuator/prometheus` is a real, working metrics endpoint in every environment including production. What's not verified is whether any Prometheus server is actually configured to scrape it today — there's no scrape config or dashboard in this repo or the GCP project confirming one is.

AI analysis defaults to a deterministic mock provider for demo reliability and zero inference cost. Real Anthropic integration is implemented behind a Strangler Fig feature flag — set `ANTHROPIC_API_KEY` to enable it.

### Deploy Pipeline

```mermaid
flowchart TD
    subgraph ci["GitHub Actions -- CI only, not wired to deploy"]
        Push["git push"] --> GHA["test + build"] --> GHCR[("GHCR")]
    end

    subgraph deploy["Actual production deploy -- manual today"]
        Submit["gcloud builds submit"] --> CB["Cloud Build"] --> AR[("Artifact Registry")] --> CR["Cloud Run: aetherops"]
    end

    GHCR ~~~ Submit
```

These are two disconnected paths today. GitHub Actions (`.github/workflows/ci.yml`) runs the test suite and pushes an image to GHCR on every push, but nothing consumes that image — it doesn't trigger a deploy. The image actually running in production is built and shipped by hand: `gcloud builds submit` (Cloud Build, pushing to Artifact Registry) followed by `gcloud run deploy`, both run manually from a developer's machine.

---

## Tech Stack

| Technology | Purpose |
|---|---|
| Java 17 + Spring Boot 3.4.1 | Core framework, dependency injection, auto-configuration |
| PostgreSQL + Flyway | Relational persistence with versioned schema migrations (Cloud SQL in production) |
| Redis (Lettuce / Redisson) | Distributed rate limiting, response caching, distributed locks (Memorystore in production) |
| Apache Kafka | Asynchronous event streaming, Dead Letter Queue, Transactional Outbox — runs in local docker-compose only; no broker configured in production |
| Resilience4j | Circuit breaker, retry with exponential backoff, bulkhead isolation |
| Micrometer + Prometheus | `/actuator/prometheus` metrics endpoint exposed in every environment; no confirmed scraper deployed |
| Micrometer Tracing + Zipkin | Distributed tracing code path — runs in local docker-compose only; no collector configured in production |
| Spring Security + JWT | Stateless authentication, role-based authorization |
| Testcontainers | Integration tests against real PostgreSQL and Redis instances |
| Docker + Kubernetes | Multi-stage image build, namespace-scoped K8s manifests, HPA |
| GitHub Actions | CI pipeline (test + build + push to GHCR) with PR quality checks |

---

## Key Features

### Security
- Stateless JWT authentication with sliding refresh tokens
- Two-factor authentication via TOTP (Google Authenticator compatible)
- Google OAuth 2.0 social login — env-gated behind `app.google.client-id`; not configured in the current deployment, so this path is inactive today
- Per-IP rate limiting enforced at the servlet filter layer
- BCrypt password hashing with configurable strength

### Resilience
- Resilience4j circuit breaker around the Anthropic AI client — degrades gracefully to a static fallback response when the upstream is unavailable
- Retry with exponential backoff and jitter on transient AI API failures
- Bulkhead to cap concurrent AI requests and prevent thread-pool saturation

### Event-Driven
- Kafka event publishing on incident lifecycle transitions (`incident.created`, etc.) — the code path is real and unconditional, but requires a reachable broker; the current deployment has none configured, so publishes do not currently deliver
- Dead Letter Queue for events that exhaust retries — no silent drops
- Transactional Outbox pattern ensures at-least-once delivery without dual-write inconsistency

### Architecture Patterns
- A 3-step saga (create incident → record billing → deliver webhook) with one compensating action (soft-delete the incident) on failure — a real, if modest, instance of the saga pattern, not a multi-service distributed saga
- Domain-Driven Design — bounded contexts, aggregates, domain events
- API Gateway filter for cross-cutting concerns (auth, tenant resolution, rate limiting)
- Strangler Fig approach for incremental replacement of legacy incident handling

### Observability
- Micrometer metrics on every key operation, exposed at `/actuator/prometheus` — no Prometheus server is confirmed scraping it in production
- Zipkin distributed tracing with per-request trace and span propagation — code path is real, but only runs in local docker-compose; no collector is configured in production
- Spring Boot Actuator health groups: liveness, readiness, and per-dependency checks (DB, Redis, Kafka)

### Data
- Soft delete with `deletedAt` timestamps — no hard data loss on entity removal
- Idempotency keys on mutation endpoints — safe to retry without duplicate side-effects
- Redisson distributed locks for cluster-safe critical sections

### Multi-Tenant Security
- PostgreSQL Row-Level Security — tenant isolation enforced at the database level, not just application code
- API key authentication (SHA-256 hashed) as a separate auth path alongside JWT
- Webhook payloads signed with HMAC-SHA256 (same pattern as Stripe)

### Rate Limiting & Abuse Protection
- Sliding window rate limiting via Redis sorted sets (fixes the fixed-window boundary vulnerability)
- DDoS protections: request size limiting, security headers, rate-limit response headers

### Operational Intelligence
- Incident correlation engine — groups related incidents within a 5-minute window instead of duplicating
- Scheduled weekly MTTR and incident reports per tenant (cron-based)
- Audit log export (CSV/JSON, streaming response)
- Per-tenant and global feature flags via Redis
- Usage billing hooks with period aggregation

### AI & Similarity Retrieval
- Email verification on registration with Resend API delivery (24-hour expiry tokens, re-send endpoint)
- Embedding-based similar-incident retrieval (RAG-lite) — resolved incidents indexed as keyword-weighted float vectors; top-3 similar incidents with resolution notes injected into every AI analysis prompt

---

## Getting Started

### Prerequisites

- Java 17 ([Temurin](https://adoptium.net/))
- Docker (for Testcontainers and local infrastructure)
- Maven 3.9+

### Run Locally

```bash
# 1. Clone the repository (private — requires collaborator access)
git clone https://github.com/akhilleusn/aetherops.git
cd aetherops

# 2. Configure environment variables
cp .env.example .env
# Open .env and fill in DB credentials, JWT secret, and optional API keys
# ANTHROPIC_API_KEY is optional — the app runs on a deterministic mock AI provider if unset.

# 3. Start infrastructure (PostgreSQL, Redis, Kafka, Zipkin)
docker-compose up -d

# 4. Run the application
mvn spring-boot:run
```

The API will be available at `http://localhost:8080`.  
Zipkin UI: `http://localhost:9411`

---

## Running Tests

```bash
mvn clean test
```

> A large integration test suite runs against real PostgreSQL and Redis instances via Testcontainers. Docker must be running — Testcontainers pulls and starts containers automatically.

Test coverage includes: authentication flows, JWT lifecycle, TOTP enrollment, Google OAuth, multi-tenant isolation, incident grouping, AI analysis (circuit breaker + fallback), audit logging, rate limiting, Kafka event publishing, Transactional Outbox, Evidence Packs, Postmortems, Runbooks, and more.

---

## Kubernetes Deployment

The `kubernetes/` directory contains manifests for an alternative deployment path. **The live deployment actually runs on Cloud Run today**, not Kubernetes — these manifests exist in the repo but haven't been verified against the current application as it's configured now. Apply them in order:

```bash
# 1. Create the namespace
kubectl apply -f kubernetes/namespace.yaml

# 2. Fill in real base64-encoded values in the secret template
#    Encode each value with: echo -n "your-value" | base64
vi kubernetes/secret.yaml

# 3. Apply all manifests (namespace, configmap, secret, deployment, service, ingress, hpa, pdb)
kubectl apply -f kubernetes/

# 4. Verify pods are healthy
kubectl get pods -n aetherops
kubectl get hpa   -n aetherops
```

The HPA scales between 2 and 10 replicas based on CPU (70%) and memory (80%) utilisation. The PodDisruptionBudget guarantees at least one pod remains available during node maintenance or rolling updates.

---

## API Documentation

| Endpoint | Description |
|---|---|
| `http://localhost:8080/swagger-ui.html` | Interactive Swagger UI — browse and execute every API endpoint |
| `http://localhost:8080/actuator/health` | Liveness, readiness, and per-dependency health checks (DB, Redis, Kafka) |
| `http://localhost:8080/actuator/prometheus` | Prometheus metrics scrape endpoint |

Swagger UI is available in all profiles. The OpenAPI spec is generated at startup from `@Operation` and `@Schema` annotations on the controller layer.

---

## Project Structure

```
src/main/java/com/aetherops/
│
├── analysis/          # AI analysis — circuit breaker + retry + bulkhead around AI provider
├── apikey/            # API key management — SHA-256 hashed, per-tenant
├── audit/             # Immutable audit trail for every tenant action
├── auth/              # JWT, TOTP 2FA, Google OAuth, email verification, password reset
├── common/            # Shared exceptions, response wrappers, converters
├── config/            # SecurityConfig, WebConfig, feature flags, rate limit config
├── evidence/          # Evidence pack assembly from log events
├── incident/          # Core incident lifecycle — CRUD, grouping, correlation, severity
├── ingestion/         # Log event ingestion endpoint — secret masking, deduplication
├── masking/           # Secret masking service (JWT, API keys, passwords redacted pre-storage)
├── outbox/            # Transactional Outbox — at-least-once Kafka delivery
├── postmortem/        # AI-generated postmortem drafts
├── project/           # Project management — multi-project support per tenant
├── ratelimit/         # Sliding-window rate limiting via Redis sorted sets
├── report/            # Scheduled weekly MTTR / incident reports (cron)
├── retention/         # Per-tenant configurable retention window (1-365 days) — deletion is triggered explicitly via API, not scheduled or tied to plan
├── runbook/           # AI-generated safe runbooks (read-only steps only)
├── saga/              # 3-step incident-creation saga with one compensating action (soft-delete) on failure
├── security/          # HMAC webhook signing, security header filters
├── service/           # Service registry — multi-environment service catalogue
├── similarity/        # Embedding-based similar-incident retrieval (RAG-lite)
├── slack/             # Slack alerting integration
├── tenant/            # Multi-tenancy — provisioning, isolation, context propagation
├── usage/             # Usage limits, quota enforcement, billing hooks
└── webhook/           # Outbound webhook delivery with retry and HMAC signing
```

---

## License

MIT License — see [LICENSE](LICENSE) for full text.

Copyright (c) 2025 AetherOps
