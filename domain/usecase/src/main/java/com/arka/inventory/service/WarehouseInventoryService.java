package com.arka.inventory.service;

import com.arka.exceptions.InsufficientStockException;
import com.arka.inventory.gateway.WarehouseInventoryGateway;
import com.arka.product.service.ProductService;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class WarehouseInventoryService {

    private final WarehouseInventoryGateway gateway;

    public void validateGeneralStockAvailability(Long productId, int quantity) {

        int totalStock = gateway.getTotalStockByProductId(productId);

        if (totalStock < quantity) {
            throw new InsufficientStockException(
                    String.format(
                            "Insufficient stock for product id %d. Available: %d, Required: %d",
                            productId, totalStock, quantity)
            );
        }
    }
}
