# Cost estimate: 1,000 devices and 300 customers

Calculator: Google Cloud Pricing Calculator, region europe-central2 (Warsaw).
Estimate link: _paste the shared link here_
Monthly total: _copy from the calculator_

## Assumptions

| Item | Value |
|---|---|
| Devices | 1,000 machines, spread across 300 customers (about 3 per customer) |
| Telemetry rate | 1 reading every 10 seconds per machine in production (the demo simulator uses 2 seconds) |
| Messages | 1,000 / 10 s = 100 messages per second, about 259 million per month |
| Message size | about 120 bytes of JSON |
| Hot data in PostgreSQL | last 30 days of readings, older rows deleted |
| Cold data in Cloud Storage | full history, about 31 GB added per month |
| API users | 300 customers, roughly 600 dashboard/API users |

## Resources to enter in the calculator

| Component | Service | Configuration |
|---|---|---|
| MQTT broker | Compute Engine | 1 x e2-standard-2 (2 vCPU, 8 GB), 20 GB balanced disk, 1 static external IP, running 730 h/month |
| Backend | Cloud Run | 2 instances always on, 1 vCPU, 1 GiB each, CPU always allocated (MQTT subscription is a long-running connection) |
| Database | Cloud SQL for PostgreSQL | Enterprise edition, 2 vCPU, 8 GB RAM, 100 GB SSD, automated backups |
| Cache | Memorystore for Redis | Basic tier, 1 GB |
| Telemetry archive | Cloud Storage | Standard class, 31 GB stored in month 1 (grows about 31 GB per month), about 45,000 write operations per month (one batch per minute per backend instance) |
| Secrets | Secret Manager | 5 secrets |
| Network | Internet egress | about 10 GB per month (API responses and device commands; telemetry stays inside Google Cloud) |

## How the numbers were derived

- Messages per month: 100 msg/s × 86,400 s × 30 days ≈ 259 million.
- Archive growth: 259 million × 120 bytes ≈ 31 GB per month.
- PostgreSQL: 30 days of readings is about 259 million rows. With indexes that is about 40–60 GB, so 100 GB of SSD leaves headroom.
- Two backend instances share the telemetry load through an EMQX shared subscription (`$share/aetherops/factory/+/telemetry`), so each message is processed once.

## Scaling notes

- The broker is the first component to scale: EMQX can run as a cluster of several VMs behind a load balancer.
- Moving data older than 30 days out of PostgreSQL keeps the database small. The full history stays in Cloud Storage, and Nearline storage class can cut its cost further.
- The demo setup is much smaller (e2-small broker, one Cloud Run instance, free-tier storage).
