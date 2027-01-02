output "resource_group_name" {
  description = "OMS Azure Resource Group"
  value       = azurerm_resource_group.oms.name
}

output "acr_name" {
  description = "Azure Container Registry name"
  value       = azurerm_container_registry.oms.name
}

output "acr_login_server" {
  description = "Azure Container Registry login server"
  value       = azurerm_container_registry.oms.login_server
}

output "aks_cluster_name" {
  description = "Azure Kubernetes Service cluster name"
  value       = azurerm_kubernetes_cluster.oms.name
}

output "aks_kube_config_command" {
  description = "Command to connect kubectl to AKS"
  value       = "az aks get-credentials --resource-group ${azurerm_resource_group.oms.name} --name ${azurerm_kubernetes_cluster.oms.name}"
}
