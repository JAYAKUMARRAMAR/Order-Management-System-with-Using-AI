variable "subscription_id" {
  description = "Azure Subscription ID"
  type        = string
  sensitive   = true
}

variable "location" {
  description = "Azure region"
  type        = string
  default     = "southindia"
}

variable "resource_group_name" {
  description = "OMS Azure resource group name"
  type        = string
  default     = "rg-oms-dev-southindia"
}

variable "acr_name" {
  description = "Globally unique Azure Container Registry name"
  type        = string
}

variable "aks_cluster_name" {
  description = "OMS AKS cluster name"
  type        = string
  default     = "aks-oms-dev"
}

variable "node_vm_size" {
  description = "AKS system node VM size"
  type        = string
  default     = "Standard_D4s_v6"
}

variable "node_count" {
  description = "AKS system node count"
  type        = number
  default     = 2
}
