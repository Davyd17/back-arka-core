package com.arka.inventory;

import com.arka.exceptions.NotFoundException;
import com.arka.inventory.dto.WarehouseInventoryOut;
import com.arka.inventory.gateway.WarehouseGateway;
import com.arka.inventory.gateway.WarehouseInventoryGateway;
import com.arka.inventory.mapper.WarehouseInventoryMapper;
import com.arka.util.NullValidator;
import com.arka.util.pagination.PageWrapper;
import com.arka.util.pagination.PageableIn;
import lombok.RequiredArgsConstructor;
import org.mapstruct.factory.Mappers;

@RequiredArgsConstructor
public class ListWarehouseInventoryUseCase {

    private final WarehouseGateway warehouseGateway;

    private final WarehouseInventoryGateway warehouseInventoryGateway;

    private final WarehouseInventoryMapper mapper = Mappers.getMapper(
            WarehouseInventoryMapper.class);

    public PageWrapper<WarehouseInventoryOut> execute (Long warehouseId, PageableIn pageInput) {

        validateInput(warehouseId, pageInput);

        return warehouseInventoryGateway
                .listWarehouseInventoryBy(warehouseId, pageInput).map(mapper::toOut);
    }

    private void validateInput(Long warehouseId, PageableIn pageInput){

        NullValidator.validate(warehouseId, "warehouse_id");
        NullValidator.validate(pageInput, "page_input");

        if (!warehouseGateway.existsById(warehouseId)){
            throw new NotFoundException(String.format(
                    "warehouse with id %d not found", warehouseId));
        }

    }
}
