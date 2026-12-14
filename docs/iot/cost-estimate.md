# Cost estimate: 1,000 devices and 300 customers

Calculator: Google Cloud Pricing Calculator, region europe-central2 (Warsaw).
Estimate link: https://cloud.google.com/products/calculator/estimate-preview/CiQ3NDU0YTU5Yy03NGRlLTRhY2EtOGJlNS1kMDYxMDkzZThhN2IQAQ%3D%3D

**Total: $366.98 per month (about $4,404 per year)**, list prices in USD as of December 14, 2026, no committed use discounts.

| Component | Service | Monthly cost |
|---|---|---|
| MQTT broker | Compute Engine, e2-standard-2, 730 h, 20 GB disk | $61.79 |
| Backend | Cloud Run, instance-based billing, 2 instances always on (minimum instances = 2), 1 vCPU / 1 GiB each, 8 GiB internet egress | $126.98 |
| Database | Cloud SQL for PostgreSQL, db-standard-2 (2 vCPU, 7.5 GB), 100 GB SSD | $138.81 |
| Cache | Memorystore for Redis, Basic tier, 1 GB | $38.69 |
| Telemetry archive | Cloud Storage, Standard, 31 GB | $0.71 |
| Secrets | Secret Manager, 5 secrets (first 6 versions are free) | $0.00 |
| **Total** | | **$366.98** |

Per customer: $366.98 / 300 customers ≈ **$1.22 per customer per month**, or about **$0.37 per device per month** for 1,000 devices.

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
| Backend | Cloud Run | Instance-based billing, 2 instances always on, 1 vCPU, 1 GiB each (the MQTT subscription is a long-running connection, so CPU must stay allocated) |
| Database | Cloud SQL for PostgreSQL | Enterprise edition, 2 vCPU, 7.5 GB RAM, 100 GB SSD, automated backups |
| Cache | Memorystore for Redis | Basic tier, 1 GB |
| Telemetry archive | Cloud Storage | Standard class, 31 GB stored in month 1 (grows about 31 GB per month), about 45,000 write operations per month (one batch per minute per backend instance) |
| Secrets | Secret Manager | 5 secrets |
| Network | Internet egress | 8 GiB per month, entered in the Cloud Run entry (API responses and device commands; telemetry stays inside Google Cloud) |

## How the numbers were derived

- Messages per month: 100 msg/s × 86,400 s × 30 days ≈ 259 million.
- Archive growth: 259 million × 120 bytes ≈ 31 GB per month.
- PostgreSQL: 30 days of readings is about 259 million rows. With indexes that is about 40 to 60 GB, so 100 GB of SSD leaves headroom.
- Backend: 2 instances × 730 h = 1,460 instance-hours of 1 vCPU and 1 GiB. The calculator prices this with Warsaw's Tier 2 Cloud Run rates, which come to $126.14, plus $0.84 for 8 GiB of egress.
- Two backend instances share the telemetry load through an EMQX shared subscription (`$share/aetherops/factory/+/telemetry`), so each message is processed once.

## Scaling notes

- The broker is the first component to scale: EMQX can run as a cluster of several VMs behind a load balancer.
- Moving data older than 30 days out of PostgreSQL keeps the database small. The full history stays in Cloud Storage, and Nearline storage class can cut its cost further.
- A 1-year committed use discount on Cloud Run and Compute Engine would lower the always-on costs.
- The demo setup is much smaller (e2-small broker, one Cloud Run instance, free-tier storage).
