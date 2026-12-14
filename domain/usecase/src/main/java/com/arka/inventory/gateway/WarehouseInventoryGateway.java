package com.arka.inventory.gateway;

import com.arka.entities.inventory.WarehouseInventory;
import com.arka.inventory.dto.WarehouseInventoryOut;
import com.arka.report.dto.LowStockReportData;
import com.arka.util.pagination.PageWrapper;
import com.arka.util.pagination.PageableIn;

import java.util.List;
import java.util.Optional;

public interface WarehouseInventoryGateway {

    Optional<WarehouseInventory> findInventoryFor(Long productId, Long warehouseId);

    WarehouseInventory save(WarehouseInventory inventory);

    List<LowStockReportData.Item> listLowStockInventoryByWarehouseId(
            Long warehouseId, int threshold);

    int getTotalStockByProductId(Long productId);

    PageWrapper<WarehouseInventory> listWarehouseInventoryBy(Long warehouseId, PageableIn pageInput);
}
