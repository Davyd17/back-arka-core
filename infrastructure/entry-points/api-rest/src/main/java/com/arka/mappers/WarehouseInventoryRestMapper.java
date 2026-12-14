package com.arka.mappers;

import com.arka.inventory.dto.WarehouseInventoryOut;
import com.arka.response.get.WarehouseInventoryResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface WarehouseInventoryRestMapper {

    WarehouseInventoryResponse toResponse(WarehouseInventoryOut output);
}
