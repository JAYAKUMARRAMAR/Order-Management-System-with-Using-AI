package com.jayakumar.product.exception;

public class InventoryProvisioningException extends RuntimeException {

    public InventoryProvisioningException(Long productId, Throwable cause) {
        super(
                "Product was saved with ID " + productId
                        + ", but inventory creation failed. "
                        + "Inventory provisioning requires attention.",
                cause
        );
    }
}
