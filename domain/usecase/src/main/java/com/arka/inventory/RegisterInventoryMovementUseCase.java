package com.arka.inventory;

import com.arka.entities.Employee;
import com.arka.entities.Warehouse;
import com.arka.entities.inventory.InventoryMovement;
import com.arka.entities.inventory.WarehouseInventory;
import com.arka.entities.product.Product;
import com.arka.exceptions.InsufficientStockException;
import com.arka.inventory.dto.CreateInventoryMovementIn;
import com.arka.inventory.dto.CreateInventoryMovementOut;
import com.arka.inventory.gateway.WarehouseInventoryGateway;
import com.arka.inventory.mapper.InventoryMovementMapper;
import com.arka.enums.InventoryMovementType;
import com.arka.inventory.service.WarehouseService;
import com.arka.party.service.EmployeeService;
import com.arka.inventory.service.WarehouseInventoryService;
import com.arka.product.service.ProductService;
import com.arka.util.NullValidator;
import lombok.RequiredArgsConstructor;
import org.mapstruct.factory.Mappers;

import java.util.Optional;

@RequiredArgsConstructor
public class RegisterInventoryMovementUseCase {

    private final InventoryMovementMapper movementMapper =
            Mappers.getMapper(InventoryMovementMapper.class);

    private final WarehouseInventoryGateway inventoryGateway;

    private final EmployeeService employeeService;
    private final ProductService productService;
    private final WarehouseService warehouseService;

    public CreateInventoryMovementOut execute(CreateInventoryMovementIn input) {

        NullValidator.validate(input, "input");

        Employee foundEmployee = employeeService.findById(input.employeeId());

        WarehouseInventory inventory = inventoryGateway
                .findInventoryFor(input.productId(), input.warehouseId())
                .orElseGet(() -> {

                    checkNewInventoryMovement(
                            input.type(), input.productId(), input.warehouseId());

                    Product foundProduct = productService.findById(input.productId());
                    Warehouse foundWarehouse = warehouseService.findById(input.warehouseId());

                    return WarehouseInventory.create(foundWarehouse, foundProduct);

                });

        updateStock(inventory, input, foundEmployee);

        addNotesToMovementIfPresent(
                inventory.getInventoryMovements().peek(), input.notes());

        WarehouseInventory saved = inventoryGateway.save(inventory);

        return movementMapper.toOut(saved.getInventoryMovements().peek());
    }

    private void checkNewInventoryMovement(
            InventoryMovementType movementType,
            Long productId, Long warehouseId){

        if (movementType == InventoryMovementType.OUT)
            throw new InsufficientStockException(String.format(
                    "Stock for product %d in warehouse %d not found," +
                            " OUT movement can't be done", productId, warehouseId));
    }

    private void updateStock(
            WarehouseInventory inventory, CreateInventoryMovementIn input, Employee responsible) {

        if(input.type() == InventoryMovementType.IN){
            inventory.addStock(input.quantity(), responsible);
        } else {
            inventory.removeStock(input.quantity(), responsible);
        }
    }

    private void addNotesToMovementIfPresent(InventoryMovement movement, String notes) {
        if (movement != null && notes != null && !notes.isBlank())
            movement.updateNotes(notes);
    }
}
