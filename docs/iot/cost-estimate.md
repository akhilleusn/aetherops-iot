# Cost estimate (Google Cloud Pricing Calculator)

Estimate link: _add the shared link from https://cloud.google.com/products/calculator here_

Components to enter in the calculator, region europe-central2 (Warsaw):

| Component | Service | Configuration used for the estimate |
|---|---|---|
| MQTT broker | Compute Engine | 1 x e2-small, 10 GB balanced persistent disk, 1 static external IP |
| Backend | Cloud Run | 1 vCPU, 512 MiB, min instances 1 (keeps the MQTT subscription alive) |
| Database | Cloud SQL for PostgreSQL | db-f1-micro or db-g1-small, 10 GB SSD |
| Cache | Memorystore for Redis | Basic tier, 1 GB |
| Telemetry archive | Cloud Storage | Standard class, estimated GB per month from the formula below |
| Network | Egress | Commands and API responses only; telemetry stays inside Google Cloud |

Telemetry volume per machine: one reading every 2 seconds is about 1.3 million readings per month. At roughly 120 bytes per JSON line that is about 160 MB per machine per month in Cloud Storage.

| Scenario | Machines | Archive per month |
|---|---|---|
| Pilot | 5 | ~0.8 GB |
| Small factory | 50 | ~8 GB |
| Growth | 500 | ~80 GB |

Notes:
- Cloud Run needs at least one instance running at all times, because the MQTT subscription lives inside the backend process.
- Telemetry older than 30 days can be deleted from PostgreSQL, because the full history stays in Cloud Storage.
