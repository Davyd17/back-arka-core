package com.arka.response.get;


import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Warehouse inventory entry for a specific product")
public record WarehouseInventoryResponse(

        @Schema(description = "Unique identifier of the warehouse inventory record", example = "101")
        Long id,

        @Schema(description = "Product details associated with this inventory record")
        Product product,

        @Schema(description = "Current available stock quantity", example = "45")
        int stock
) {

    @Schema(name = "WarehouseInventoryProduct", description = "Summary of the product in inventory")
    public record Product(

            @Schema(description = "Product identifier", example = "12")
            Long id,

            @Schema(description = "Stock keeping unit code", example = "SKU-WH1-0012")
            String sku,

            @Schema(description = "Product display name", example = "Wireless Mechanical Keyboard")
            String name,

            @Schema(description = "Whether the product is active", example = "true")
            boolean active,

            @Schema(description = "Product category name", example = "Peripherals")
            String category
    ) {
    }
}
