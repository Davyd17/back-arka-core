package com.arka.inventory.warehouse;

import com.arka.employee.EmployeeEntityMapper;
import com.arka.employee.EmployeeEntityMapperImpl;
import com.arka.entities.Employee;
import com.arka.entities.inventory.InventoryMovement;
import com.arka.entities.inventory.WarehouseInventory;
import com.arka.enums.InventoryMovementType;
import com.arka.factory.EmployeeTestDataFactory;
import com.arka.factory.ProductTestDataFactory;
import com.arka.factory.WarehouseTestDataFactory;
import com.arka.inventory.movements.InventoryMovementEntityMapperImpl;
import com.arka.product.ProductEntity;
import com.arka.product.ProductEntityMapper;
import com.arka.product.ProductEntityMapperImpl;
import com.arka.report.dto.LowStockReportData;
import com.arka.util.pagination.PageSortDirection;
import com.arka.util.pagination.PageWrapper;
import com.arka.util.pagination.PageableIn;
import com.arka.warehouse.WarehouseEntity;
import com.arka.warehouse.WarehouseEntityMapper;
import com.arka.warehouse.WarehouseEntityMapperImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({WarehouseInventoryServiceAdapter.class,
        WarehouseInventoryEntityMapperImpl.class,
        InventoryMovementEntityMapperImpl.class,
        ProductEntityMapperImpl.class,
        EmployeeEntityMapperImpl.class,
        WarehouseEntityMapperImpl.class})
@ActiveProfiles("test")
class WarehouseInventoryServiceAdapterTest {

    @Autowired
    private WarehouseInventoryRepository warehouseInventoryRepository;

    @Autowired
    private ProductEntityMapper productEntityMapper;

    @Autowired
    private WarehouseEntityMapper warehouseEntityMapper;

    @Autowired
    private WarehouseInventoryServiceAdapter warehouseInventoryServiceAdapter;

    @Autowired
    private EmployeeEntityMapper employeeEntityMapper;

    @Autowired
    private TestEntityManager entityManager;

    private ProductTestDataFactory productTestDataFactory;
    private WarehouseTestDataFactory warehouseTestDataFactory;
    private EmployeeTestDataFactory employeeTestDataFactory;

    private ProductEntity persistedProduct;
    private WarehouseEntity persistedWarehouse;

    @BeforeEach
    void setUp() {
        productTestDataFactory = new ProductTestDataFactory(entityManager);
        warehouseTestDataFactory = new WarehouseTestDataFactory(entityManager);
        employeeTestDataFactory = new EmployeeTestDataFactory(entityManager);

        persistedProduct = productTestDataFactory.createProduct();
        persistedWarehouse = warehouseTestDataFactory.createWarehouse();
    }

    // ---------- helpers ----------

    private WarehouseInventory newInventory(WarehouseEntity warehouse, ProductEntity product) {
        return WarehouseInventory.create(
                warehouseEntityMapper.toDomain(warehouse),
                productEntityMapper.toDomain(product));
    }

    private Employee persistedEmployee() {
        return employeeEntityMapper.toDomain(employeeTestDataFactory.createEmployee());
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    // ---------- save ----------

    @Test
    void shouldSaveNewInventoryWithZeroStockAndNoMovements() {
        // Given: a freshly created inventory starts empty
        WarehouseInventory warehouseInventory = newInventory(persistedWarehouse, persistedProduct);

        // When
        WarehouseInventory savedInventory =
                warehouseInventoryServiceAdapter.save(warehouseInventory);
        flushAndClear();

        // Then
        assertNotNull(savedInventory.getId());
        assertEquals(0, savedInventory.getStock());

        WarehouseInventoryEntity found =
                warehouseInventoryRepository.findById(savedInventory.getId()).orElseThrow();

        assertEquals(0, found.getStock());
        assertEquals(persistedProduct.getName(), found.getProduct().getName());
        assertTrue(found.getInventoryMovements().isEmpty());
    }

    @Test
    void shouldSaveInventoryWithStockAddedAfterCreation() {
        // Given
        WarehouseInventory warehouseInventory = newInventory(persistedWarehouse, persistedProduct);
        warehouseInventory.addStock(60, persistedEmployee());

        // When
        WarehouseInventory savedInventory =
                warehouseInventoryServiceAdapter.save(warehouseInventory);
        flushAndClear();

        // Then
        assertEquals(60, savedInventory.getStock());

        WarehouseInventoryEntity found =
                warehouseInventoryRepository.findById(savedInventory.getId()).orElseThrow();

        assertEquals(60, found.getStock());
        assertEquals(1, found.getInventoryMovements().size());
    }

    @Test
    void shouldMaintainInventoryMovementBidirectionalRelationShipWhenAddStock() {
        // Given
        WarehouseInventory warehouseInventory = newInventory(persistedWarehouse, persistedProduct);

        // Adding stock records a new movement (previous 0 -> new 60)
        warehouseInventory.addStock(60, persistedEmployee());

        // When
        WarehouseInventory savedInventory =
                warehouseInventoryServiceAdapter.save(warehouseInventory);

        // Then
        assertFalse(savedInventory.getInventoryMovements().isEmpty());

        InventoryMovement savedMovement = savedInventory.getInventoryMovements().getFirst();
        assertNotNull(savedMovement);
        assertEquals(InventoryMovementType.IN, savedMovement.getType());
        assertEquals(0, savedMovement.getPreviousStock());
        assertEquals(60, savedMovement.getNewStock());

        WarehouseInventoryEntity inventoryEntity = warehouseInventoryRepository
                .findById(savedInventory.getId()).orElseThrow();

        assertFalse(inventoryEntity.getInventoryMovements().isEmpty());

        inventoryEntity.getInventoryMovements().forEach(m ->
                assertNotNull(m.getWarehouseInventory(),
                        "Each movement should reference back to its warehouse inventory"));
    }

    // ---------- findInventoryFor(productId, warehouseId) ----------

    @Test
    void shouldFindInventoryByProductAndWarehouse() {
        // Given
        WarehouseInventory saved = warehouseInventoryServiceAdapter.save(
                newInventory(persistedWarehouse, persistedProduct));
        flushAndClear();

        // When
        Optional<WarehouseInventory> result =
                warehouseInventoryServiceAdapter.findInventoryFor(
                        persistedProduct.getId(), persistedWarehouse.getId());

        // Then
        assertTrue(result.isPresent());
        assertEquals(saved.getId(), result.get().getId());
        assertEquals(persistedProduct.getId(), result.get().getProduct().getId());
        assertEquals(persistedWarehouse.getId(), result.get().getWarehouse().getId());
    }

    @Test
    void shouldReturnEmptyWhenProductHasNoInventoryInThatWarehouse() {
        // Given: the product has stock in one warehouse only
        warehouseInventoryServiceAdapter.save(
                newInventory(persistedWarehouse, persistedProduct));

        WarehouseEntity otherWarehouse = warehouseTestDataFactory.createWarehouse();
        flushAndClear();

        // When
        Optional<WarehouseInventory> result =
                warehouseInventoryServiceAdapter.findInventoryFor(
                        persistedProduct.getId(), otherWarehouse.getId());

        // Then
        assertTrue(result.isEmpty());
    }

    @Test
    void shouldReturnEmptyWhenWarehouseHasNoInventoryForThatProduct() {
        // Given
        warehouseInventoryServiceAdapter.save(
                newInventory(persistedWarehouse, persistedProduct));

        ProductEntity otherProduct = productTestDataFactory.createProduct();
        flushAndClear();

        // When
        Optional<WarehouseInventory> result =
                warehouseInventoryServiceAdapter.findInventoryFor(
                        otherProduct.getId(), persistedWarehouse.getId());

        // Then
        assertTrue(result.isEmpty());
    }

    // ---------- low stock ----------

    @Test
    void shouldListLowStockInventoryByWarehouseId() {
        // Given
        Employee responsible = persistedEmployee();

        WarehouseInventory lowStockInventory = newInventory(persistedWarehouse, persistedProduct);
        lowStockInventory.addStock(5, responsible);

        ProductEntity normalStockProduct = productTestDataFactory.createProduct();

        WarehouseInventory normalStockInventory = newInventory(persistedWarehouse, normalStockProduct);
        normalStockInventory.addStock(50, responsible);

        warehouseInventoryServiceAdapter.save(lowStockInventory);
        warehouseInventoryServiceAdapter.save(normalStockInventory);

        int threshold = 10;

        // When
        List<LowStockReportData.Item> result =
                warehouseInventoryServiceAdapter.listLowStockInventoryByWarehouseId(
                        persistedWarehouse.getId(), threshold);

        // Then
        assertEquals(1, result.size());

        LowStockReportData.Item item = result.getFirst();

        assertEquals(persistedProduct.getId(), item.productId());
        assertEquals(5, item.stock());
        assertEquals(persistedProduct.getSku(), item.sku());
        assertEquals(persistedProduct.getName(), item.name());
        assertEquals(persistedProduct.getCategory().getName(), item.category());
    }

    // ---------- listWarehouseInventoryBy(warehouseId, pageInput) ----------

    @Test
    void shouldListWarehouseInventoryByWarehouseId() {
        // Given
        ProductEntity secondProduct = productTestDataFactory.createProduct();
        WarehouseEntity otherWarehouse = warehouseTestDataFactory.createWarehouse();

        WarehouseInventory firstInventory = warehouseInventoryServiceAdapter.save(
                newInventory(persistedWarehouse, persistedProduct));
        WarehouseInventory secondInventory = warehouseInventoryServiceAdapter.save(
                newInventory(persistedWarehouse, secondProduct));
        warehouseInventoryServiceAdapter.save(
                newInventory(otherWarehouse, persistedProduct));

        flushAndClear();

        PageableIn pageInput = new PageableIn(0, 10, "id", PageSortDirection.ASC);

        // When
        PageWrapper<WarehouseInventory> result =
                warehouseInventoryServiceAdapter.listWarehouseInventoryBy(
                        persistedWarehouse.getId(), pageInput);

        // Then
        assertNotNull(result);
        assertEquals(2, result.content().size());
        assertEquals(2L, result.totalElements());
        assertTrue(result.content().stream()
                .allMatch(inv -> inv.getWarehouse().getId().equals(persistedWarehouse.getId())));
        assertTrue(result.content().stream()
                .map(WarehouseInventory::getId)
                .toList()
                .containsAll(List.of(firstInventory.getId(), secondInventory.getId())));
    }

    @Test
    void
    shouldReturnEmptyPageWrapperWhenNoInventoryExistsForWarehouse() {
        // Given
        WarehouseEntity emptyWarehouse = warehouseTestDataFactory.createWarehouse();
        flushAndClear();

        PageableIn pageInput = new PageableIn(0, 10, "id", PageSortDirection.ASC);

        // When
        PageWrapper<WarehouseInventory> result =
                warehouseInventoryServiceAdapter.listWarehouseInventoryBy(
                        emptyWarehouse.getId(), pageInput);

        // Then
        assertNotNull(result);
        assertTrue(result.content().isEmpty());
        assertEquals(0L, result.totalElements());
    }
}
