package com.arka.inventory.dto;

public record WarehouseInventoryOut (

        Long id,
        Product product,
        int stock

) {
    public record Product (
            Long id,
            String sku,
            String name,
            boolean active,
            String category
    ){}

}
