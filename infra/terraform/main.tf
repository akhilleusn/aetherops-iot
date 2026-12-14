terraform {
  required_version = ">= 1.5"

  required_providers {
    google = {
      source  = "hashicorp/google"
      version = "~> 6.0"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.6"
    }
  }
}

provider "google" {
  project = var.project_id
  region  = var.region
  zone    = var.zone
}

resource "random_password" "emqx_dashboard" {
  length  = 20
  special = false
}

resource "random_id" "suffix" {
  byte_length = 3
}

resource "google_compute_firewall" "mqtt" {
  name    = "${var.name}-allow-mqtt"
  network = "default"

  allow {
    protocol = "tcp"
    ports    = ["1883", "18083"]
  }

  source_ranges = ["0.0.0.0/0"]
  target_tags   = ["${var.name}-mqtt"]
}

resource "google_compute_instance" "broker" {
  name         = "${var.name}-broker"
  machine_type = var.machine_type
  tags         = ["${var.name}-mqtt"]

  boot_disk {
    initialize_params {
      image = "debian-cloud/debian-12"
      size  = 20
    }
  }

  network_interface {
    network = "default"
    access_config {}
  }

  metadata_startup_script = templatefile("${path.module}/startup.sh.tftpl", {
    emqx_dashboard_password = random_password.emqx_dashboard.result
  })
}

resource "google_storage_bucket" "telemetry_archive" {
  name                        = "${var.name}-telemetry-${random_id.suffix.hex}"
  location                    = var.region
  storage_class               = "STANDARD"
  uniform_bucket_level_access = true
  force_destroy               = true

  lifecycle_rule {
    condition {
      age = 30
    }
    action {
      type          = "SetStorageClass"
      storage_class = "NEARLINE"
    }
  }
}
