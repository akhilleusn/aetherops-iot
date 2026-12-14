# Infrastructure as Code (Terraform, Google Cloud)

Creates the AetherOps Industrial infrastructure in europe-central2 (Warsaw):

| Resource | What it is |
|---|---|
| `google_compute_instance.broker` | Debian 12 VM running Docker with EMQX (MQTT broker), PostgreSQL 17 and Redis 7 |
| `google_compute_firewall.mqtt` | Opens 1883 (MQTT) and 18083 (EMQX dashboard) to the VM |
| `google_storage_bucket.telemetry_archive` | Cold storage for telemetry, moved to Nearline after 30 days |
| `random_password.emqx_dashboard` | Random EMQX admin password instead of the default `public` |

PostgreSQL only listens on 127.0.0.1, and its password is generated on the VM, so it never appears in Terraform state.

## Run it

In Google Cloud Shell (Terraform is preinstalled):

```bash
cd infra/terraform
terraform init
terraform plan -var="project_id=YOUR_PROJECT_ID"
terraform apply -var="project_id=YOUR_PROJECT_ID"
```

After about 2 minutes the startup script has installed Docker and started the containers. Check them:

```bash
gcloud compute ssh aetherops-iac-broker --zone=europe-central2-a --command="sudo docker ps"
```

The EMQX dashboard is at the `emqx_dashboard_url` output. Log in as `admin` with:

```bash
terraform output -raw emqx_dashboard_password
```

## Clean up

```bash
terraform destroy -var="project_id=YOUR_PROJECT_ID"
```
