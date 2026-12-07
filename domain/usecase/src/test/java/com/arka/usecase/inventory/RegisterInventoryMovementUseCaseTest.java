package com.arka.usecase.inventory;

import com.arka.entities.Employee;
import com.arka.entities.Warehouse;
import com.arka.entities.information.Contact;
import com.arka.entities.inventory.InventoryMovement;
import com.arka.entities.inventory.WarehouseInventory;
import com.arka.entities.product.Product;
import com.arka.entities.product.ProductCategory;
import com.arka.enums.InventoryMovementType;
import com.arka.exceptions.InsufficientStockException;
import com.arka.exceptions.NotFoundException;
import com.arka.inventory.RegisterInventoryMovementUseCase;
import com.arka.inventory.dto.CreateInventoryMovementIn;
import com.arka.inventory.dto.CreateInventoryMovementOut;
import com.arka.inventory.gateway.WarehouseInventoryGateway;
import com.arka.inventory.service.WarehouseService;
import com.arka.party.service.EmployeeService;
import com.arka.product.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RegisterInventoryMovementUseCaseTest {

    // Different values on purpose: a swapped argument would break the tests
    private static final Long PRODUCT_ID = 7L;
    private static final Long EMPLOYEE_ID = 1L;
    private static final Long WAREHOUSE_ID = 3L;

    @Mock private WarehouseInventoryGateway inventoryGateway;
    @Mock private EmployeeService employeeService;
    @Mock private ProductService productService;
    @Mock private WarehouseService warehouseService;

    @InjectMocks
    private RegisterInventoryMovementUseCase useCase;

    @Captor
    private ArgumentCaptor<WarehouseInventory> savedCaptor;

    private Employee employee;
    private Warehouse warehouse;
    private Product product;

    @BeforeEach
    void setUp() {
        Contact contact = new Contact(1L, "Jhon", "Doe", "warehouse manager",
                null, "employee@arka.com", new ArrayList<>(), new ArrayList<>(), true);

        employee = new Employee(EMPLOYEE_ID, 1234, contact);
        warehouse = new Warehouse(WAREHOUSE_ID, true, null);
        product = buildProduct(PRODUCT_ID);
    }

    // ---------- helpers ----------

    private Product buildProduct(long id) {
        return new Product(id, "PT-00" + id, "test product-" + id, null,
                BigDecimal.valueOf(20.00), new HashMap<>(),
                ProductCategory.create("Test category"), true);
    }

    private WarehouseInventory existingInventory(int stock) {
        return new WarehouseInventory(1L, stock, warehouse, product, new ArrayDeque<>());
    }

    private CreateInventoryMovementIn input(InventoryMovementType type, int quantity, String notes) {
        return new CreateInventoryMovementIn(type, quantity, notes,
                PRODUCT_ID, EMPLOYEE_ID, WAREHOUSE_ID);
    }

    // Match the parameter order of your gateway method
    private void givenInventoryExists(WarehouseInventory inventory) {
        when(inventoryGateway.findInventoryFor(PRODUCT_ID, WAREHOUSE_ID))
                .thenReturn(Optional.of(inventory));
    }

    private void givenNoInventoryExists() {
        when(inventoryGateway.findInventoryFor(PRODUCT_ID, WAREHOUSE_ID))
                .thenReturn(Optional.empty());
    }

    private void givenSaveReturnsItsArgument() {
        when(inventoryGateway.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    // ---------- input validation ----------

    @Test
    void shouldThrowWhenInputIsNull() {
        assertThrows(IllegalArgumentException.class, () -> useCase.execute(null));
    }

    @Test
    void shouldFailWhenEmployeeDoesNotExist() {
        when(employeeService.findById(EMPLOYEE_ID))
                .thenThrow(new NotFoundException("employee not found"));

        assertThrows(NotFoundException.class,
                () -> useCase.execute(input(InventoryMovementType.IN, 10, null)));

        verifyNoInteractions(inventoryGateway);
    }

    // ---------- existing inventory ----------

    @Test
    void shouldAddStockToExistingInventoryWhenTypeIsIN() {
        when(employeeService.findById(EMPLOYEE_ID)).thenReturn(employee);
        givenInventoryExists(existingInventory(20));
        givenSaveReturnsItsArgument();

        useCase.execute(input(InventoryMovementType.IN, 10, null));

        verify(inventoryGateway).save(savedCaptor.capture());
        assertEquals(30, savedCaptor.getValue().getStock());
        verifyNoInteractions(productService, warehouseService);
    }

    @Test
    void shouldRemoveStockFromExistingInventoryWhenTypeIsOUT() {
        when(employeeService.findById(EMPLOYEE_ID)).thenReturn(employee);
        givenInventoryExists(existingInventory(20));
        givenSaveReturnsItsArgument();

        useCase.execute(input(InventoryMovementType.OUT, 10, null));

        verify(inventoryGateway).save(savedCaptor.capture());
        assertEquals(10, savedCaptor.getValue().getStock());
        verifyNoInteractions(productService, warehouseService);
    }

    @Test
    void shouldRecordMovementWithPreviousAndNewStock() {
        when(employeeService.findById(EMPLOYEE_ID)).thenReturn(employee);
        givenInventoryExists(existingInventory(20));
        givenSaveReturnsItsArgument();

        useCase.execute(input(InventoryMovementType.IN, 10, null));

        verify(inventoryGateway).save(savedCaptor.capture());
        assertEquals(1, savedCaptor.getValue().getInventoryMovements().size());

        InventoryMovement movement = savedCaptor.getValue().getInventoryMovements().getFirst();
        assertEquals(InventoryMovementType.IN, movement.getType());
        assertEquals(10, movement.getQuantity());
        assertEquals(20, movement.getPreviousStock());
        assertEquals(30, movement.getNewStock());
    }

    @Test
    void shouldStoreNotesWhenProvided() {
        when(employeeService.findById(EMPLOYEE_ID)).thenReturn(employee);
        givenInventoryExists(existingInventory(20));
        givenSaveReturnsItsArgument();

        useCase.execute(input(InventoryMovementType.IN, 10, "Supplier delivery"));

        verify(inventoryGateway).save(savedCaptor.capture());
        assertEquals("Supplier delivery",
                savedCaptor.getValue().getInventoryMovements().getFirst().getNotes());
    }

    @Test
    void shouldReturnTheRegisteredMovement() {
        when(employeeService.findById(EMPLOYEE_ID)).thenReturn(employee);
        givenInventoryExists(existingInventory(20));
        givenSaveReturnsItsArgument();

        CreateInventoryMovementOut result =
                useCase.execute(input(InventoryMovementType.OUT, 5, null));

        assertEquals(InventoryMovementType.OUT, result.type());
        assertEquals(5, result.quantity());
        assertEquals(20, result.previousStock());
        assertEquals(15, result.newStock());
    }

    @Test
    void shouldRejectOutLargerThanAvailableStock() {
        when(employeeService.findById(EMPLOYEE_ID)).thenReturn(employee);
        givenInventoryExists(existingInventory(5));

        assertThrows(InsufficientStockException.class,
                () -> useCase.execute(input(InventoryMovementType.OUT, 10, null)));

        verify(inventoryGateway, never()).save(any());
    }

    // ---------- no inventory yet ----------

    @Test
    void shouldOpenInventoryWhenTypeIsINAndNoneExists() {
        when(employeeService.findById(EMPLOYEE_ID)).thenReturn(employee);
        givenNoInventoryExists();
        when(productService.findById(PRODUCT_ID)).thenReturn(product);
        when(warehouseService.findById(WAREHOUSE_ID)).thenReturn(warehouse);
        givenSaveReturnsItsArgument();

        useCase.execute(input(InventoryMovementType.IN, 15, null));

        verify(inventoryGateway).save(savedCaptor.capture());
        WarehouseInventory saved = savedCaptor.getValue();

        assertEquals(15, saved.getStock());
        assertSame(product, saved.getProduct());
        assertSame(warehouse, saved.getWarehouse());

        assertEquals(1, saved.getInventoryMovements().size());
        InventoryMovement first = saved.getInventoryMovements().getFirst();
        assertEquals(0, first.getPreviousStock());
        assertEquals(15, first.getNewStock());
    }

    @Test
    void shouldRejectOutWhenNoInventoryExists() {
        when(employeeService.findById(EMPLOYEE_ID)).thenReturn(employee);
        givenNoInventoryExists();

        assertThrows(InsufficientStockException.class,
                () -> useCase.execute(input(InventoryMovementType.OUT, 5, null)));

        verify(inventoryGateway, never()).save(any());
        verifyNoInteractions(productService, warehouseService);
    }

    @Test
    void shouldFailWhenProductDoesNotExistAndInventoryMustBeOpened() {
        when(employeeService.findById(EMPLOYEE_ID)).thenReturn(employee);
        givenNoInventoryExists();
        when(productService.findById(PRODUCT_ID))
                .thenThrow(new NotFoundException("product not found"));

        assertThrows(NotFoundException.class,
                () -> useCase.execute(input(InventoryMovementType.IN, 15, null)));

        verify(inventoryGateway, never()).save(any());
    }

    @Test
    void shouldFailWhenWarehouseDoesNotExistAndInventoryMustBeOpened() {
        when(employeeService.findById(EMPLOYEE_ID)).thenReturn(employee);
        givenNoInventoryExists();
        when(productService.findById(PRODUCT_ID)).thenReturn(product);
        when(warehouseService.findById(WAREHOUSE_ID))
                .thenThrow(new NotFoundException("warehouse not found"));

        assertThrows(NotFoundException.class,
                () -> useCase.execute(input(InventoryMovementType.IN, 15, null)));

        verify(inventoryGateway, never()).save(any());
    }
}
