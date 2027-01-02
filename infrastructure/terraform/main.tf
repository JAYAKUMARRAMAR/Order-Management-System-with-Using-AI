resource "azurerm_resource_group" "oms" {
  name     = var.resource_group_name
  location = var.location

  tags = {
    project     = "OrderManagementSystem"
    environment = "dev"
    managed_by  = "terraform"
  }
}

resource "azurerm_container_registry" "oms" {
  name                = var.acr_name
  resource_group_name = azurerm_resource_group.oms.name
  location            = azurerm_resource_group.oms.location
  sku                 = "Basic"
  admin_enabled       = false

  tags = {
    project     = "OrderManagementSystem"
    environment = "dev"
  }
}

resource "azurerm_kubernetes_cluster" "oms" {
  name                = var.aks_cluster_name
  location            = azurerm_resource_group.oms.location
  resource_group_name = azurerm_resource_group.oms.name
  dns_prefix          = "omsaksdev"
  sku_tier            = "Free"

  default_node_pool {
    name            = "system"
    node_count      = var.node_count
    vm_size         = var.node_vm_size
    type            = "VirtualMachineScaleSets"
    os_sku          = "Ubuntu"
    os_disk_size_gb = 64
    max_pods        = 30
  }

  identity {
    type = "SystemAssigned"
  }

  role_based_access_control_enabled = true

  network_profile {
    network_plugin      = "azure"
    network_plugin_mode = "overlay"
    network_policy      = "azure"
    outbound_type       = "loadBalancer"
    load_balancer_sku   = "standard"
    service_cidr        = "10.0.0.0/16"
    dns_service_ip      = "10.0.0.10"
    pod_cidr            = "10.244.0.0/16"
  }

  tags = {
    project     = "OrderManagementSystem"
    environment = "dev"
    managed_by  = "terraform"
  }
}

resource "azurerm_role_assignment" "aks_acr_pull" {
  scope                = azurerm_container_registry.oms.id
  role_definition_name = "AcrPull"
  principal_id         = azurerm_kubernetes_cluster.oms.kubelet_identity[0].object_id
  principal_type       = "ServicePrincipal"
}
