package com.arka.model.inventory;

import com.arka.entities.Employee;
import com.arka.entities.Warehouse;
import com.arka.entities.inventory.InventoryMovement;
import com.arka.entities.inventory.WarehouseInventory;
import com.arka.entities.product.Product;
import com.arka.enums.InventoryMovementType;
import com.arka.exceptions.InsufficientStockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class WarehouseInventoryTest {

    private WarehouseInventory inventory;
    private Warehouse warehouse;
    private Product product;
    private Employee employee;

    @BeforeEach
    void setUp() {
        warehouse = buildWarehouse(1L, true);
        product = buildProduct(1L, BigDecimal.valueOf(10.00), true);
        employee = buildEmployee(2L);

        inventory = WarehouseInventory.create(warehouse, product);
    }

    private Product buildProduct(Long id, BigDecimal price, boolean active) {
        return new Product(id, "SKU-00" + id, "Product " + id, null,
                price, new HashMap<>(), null, active);
    }

    private Warehouse buildWarehouse(Long id, boolean active) {
        return new Warehouse(id, active, null);
    }

    private Employee buildEmployee(Long id) {
        return new Employee(id, Math.toIntExact(10 + id), null);
    }

    // -- create --

    @Test
    void shouldCreateInventoryWithZeroStockAndNoMovements() {
        assertEquals(0, inventory.getStock());
        assertTrue(inventory.getInventoryMovements().isEmpty());
    }

    @Test
    void shouldCreateInventoryForTheGivenWarehouseAndProduct() {
        assertSame(warehouse, inventory.getWarehouse());
        assertSame(product, inventory.getProduct());
    }

    // -- addStock --

    @Test
    void shouldAddStockToEmptyInventory() {
        inventory.addStock(20, employee);

        assertEquals(20, inventory.getStock());
    }

    @Test
    void shouldAccumulateStockAcrossSeveralAdditions() {
        inventory.addStock(20, employee);
        inventory.addStock(15, employee);

        assertEquals(35, inventory.getStock());
        assertEquals(2, inventory.getInventoryMovements().size());
    }

    @Test
    void shouldAddInventoryMovementWhenAddStock() {
        inventory.addStock(10, employee);

        assertEquals(1, inventory.getInventoryMovements().size());

        InventoryMovement movement = inventory.getInventoryMovements().getFirst();
        assertThat(movement.getType()).isEqualByComparingTo(InventoryMovementType.IN);
        assertEquals(10, movement.getQuantity());
        assertEquals(0, movement.getPreviousStock());
        assertEquals(10, movement.getNewStock());
        assertSame(employee, movement.getEmployee());
    }

    @Test
    void shouldKeepLatestMovementFirst() {
        inventory.addStock(10, employee);
        inventory.addStock(5, employee);

        InventoryMovement latest = inventory.getInventoryMovements().getFirst();
        assertEquals(10, latest.getPreviousStock());
        assertEquals(15, latest.getNewStock());
    }

    @Test
    void shouldThrowWhenAddingZeroOrNegativeStock() {
        assertThrows(IllegalArgumentException.class, () -> inventory.addStock(0, employee));
        assertThrows(IllegalArgumentException.class, () -> inventory.addStock(-4, employee));

        assertEquals(0, inventory.getStock());
        assertTrue(inventory.getInventoryMovements().isEmpty());
    }

    // -- removeStock --

    @Test
    void shouldRemoveStock() {
        inventory.addStock(20, employee);

        inventory.removeStock(10, employee);

        assertEquals(10, inventory.getStock());
    }

    @Test
    void shouldAllowRemovingTheWholeStock() {
        inventory.addStock(20, employee);

        inventory.removeStock(20, employee);

        assertEquals(0, inventory.getStock());
    }

    @Test
    void shouldAddInventoryMovementWhenRemoveStock() {
        inventory.addStock(20, employee);

        inventory.removeStock(10, employee);

        // one IN from the setup plus the OUT
        assertEquals(2, inventory.getInventoryMovements().size());

        InventoryMovement movement = inventory.getInventoryMovements().getFirst();
        assertThat(movement.getType()).isEqualByComparingTo(InventoryMovementType.OUT);
        assertEquals(10, movement.getQuantity());
        assertEquals(20, movement.getPreviousStock());
        assertEquals(10, movement.getNewStock());
    }

    @Test
    void shouldThrowWhenRemovingMoreThanAvailableStock() {
        inventory.addStock(5, employee);

        assertThrows(InsufficientStockException.class,
                () -> inventory.removeStock(10, employee));

        // nothing changed: same stock, only the original IN movement
        assertEquals(5, inventory.getStock());
        assertEquals(1, inventory.getInventoryMovements().size());
    }

    @Test
    void shouldThrowWhenRemovingFromEmptyInventory() {
        assertThrows(InsufficientStockException.class,
                () -> inventory.removeStock(1, employee));

        assertEquals(0, inventory.getStock());
        assertTrue(inventory.getInventoryMovements().isEmpty());
    }

    @Test
    void shouldThrowWhenRemovingZeroOrNegativeStock() {
        inventory.addStock(20, employee);

        assertThrows(IllegalArgumentException.class, () -> inventory.removeStock(0, employee));
        assertThrows(IllegalArgumentException.class, () -> inventory.removeStock(-3, employee));

        assertEquals(20, inventory.getStock());
    }
}
