package com.arka.inventory.warehouse;

import com.arka.entities.inventory.WarehouseInventory;
import com.arka.inventory.gateway.WarehouseInventoryGateway;
import com.arka.inventory.movements.InventoryMovementEntity;
import com.arka.report.dto.LowStockReportData;
import com.arka.util.PageableMapper;
import com.arka.util.pagination.PageWrapper;
import com.arka.util.pagination.PageableIn;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class WarehouseInventoryServiceAdapter implements WarehouseInventoryGateway {

    private final WarehouseInventoryRepository repository;

    private final WarehouseInventoryEntityMapper mapper;

    @Override
    public Optional<WarehouseInventory> findInventoryFor(Long productId, Long warehouseId) {
        return repository.findByProductIdAndWarehouseId(
                productId, warehouseId).map(mapper::toDomain);
    }

    @Override
    public WarehouseInventory save(WarehouseInventory inventory) {
        WarehouseInventoryEntity inventoryEntity =
                mapper.toEntity(inventory);

        for(InventoryMovementEntity movement : inventoryEntity.getInventoryMovements()){
                movement.setWarehouseInventory(inventoryEntity);
        }

        return mapper.toDomain(repository.save(inventoryEntity));
    }

    @Override
    public List<LowStockReportData.Item> listLowStockInventoryByWarehouseId(
            Long warehouseId, int threshold) {

        return repository.findLowStockInventoryByWarehouseId(warehouseId, threshold)
                .stream()
                .map(view -> new LowStockReportData.Item(
                        view.getProductId(),
                        view.getStock(),
                        view.getSku(),
                        view.getProductName(),
                        view.getProductCategory()
                ))
                .toList();
    }

    @Override
    public int getTotalStockByProductId(Long productId) {
        return repository.getTotalStockByProductId(productId);
    }

    @Override
    public PageWrapper<WarehouseInventory> listWarehouseInventoryBy(
            Long warehouseId, PageableIn pageInput) {

        Page<WarehouseInventoryEntity> inventory = repository.findAllByWarehouseId(
                warehouseId, PageableMapper.toPageable(pageInput));

        return PageableMapper.toPageWrapper(inventory, mapper::toDomain);
    }
}
