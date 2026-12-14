package com.arka.inventory.mapper;

import com.arka.entities.inventory.WarehouseInventory;
import com.arka.inventory.dto.WarehouseInventoryOut;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface WarehouseInventoryMapper {

    @Mapping(target = "product.category", source = "product.category.name")
    WarehouseInventoryOut toOut(WarehouseInventory domain);
}
