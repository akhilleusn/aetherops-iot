output "broker_ip" {
  description = "Public IP of the MQTT broker"
  value       = google_compute_instance.broker.network_interface[0].access_config[0].nat_ip
}

output "mqtt_endpoint" {
  description = "Address devices connect to"
  value       = "mqtt://${google_compute_instance.broker.network_interface[0].access_config[0].nat_ip}:1883"
}

output "emqx_dashboard_url" {
  description = "EMQX dashboard"
  value       = "http://${google_compute_instance.broker.network_interface[0].access_config[0].nat_ip}:18083"
}

output "emqx_dashboard_password" {
  description = "EMQX dashboard password for the admin user"
  value       = random_password.emqx_dashboard.result
  sensitive   = true
}

output "telemetry_bucket" {
  description = "Cloud Storage bucket for the telemetry archive"
  value       = google_storage_bucket.telemetry_archive.name
}
