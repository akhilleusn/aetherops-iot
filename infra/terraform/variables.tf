variable "project_id" {
  description = "Google Cloud project ID"
  type        = string
}

variable "region" {
  description = "Region for the bucket"
  type        = string
  default     = "europe-central2"
}

variable "zone" {
  description = "Zone for the VM"
  type        = string
  default     = "europe-central2-a"
}

variable "name" {
  description = "Prefix for all resource names"
  type        = string
  default     = "aetherops-iac"
}

variable "machine_type" {
  description = "VM size for the broker and data services"
  type        = string
  default     = "e2-medium"
}
