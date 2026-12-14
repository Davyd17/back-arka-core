package com.arka.inventory;

import com.arka.entities.Warehouse;
import com.arka.entities.inventory.WarehouseInventory;
import com.arka.entities.product.Product;
import com.arka.entities.product.ProductCategory;
import com.arka.exceptions.NotFoundException;
import com.arka.inventory.dto.WarehouseInventoryOut;
import com.arka.inventory.gateway.WarehouseGateway;
import com.arka.inventory.gateway.WarehouseInventoryGateway;
import com.arka.inventory.mapper.WarehouseInventoryMapper;
import com.arka.util.pagination.PageSortDirection;
import com.arka.util.pagination.PageWrapper;
import com.arka.util.pagination.PageableIn;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ListWarehouseInventoryUseCaseTest {

    private static final Long WAREHOUSE_ID = 3L;

    @Mock private WarehouseGateway warehouseGateway;
    @Mock private WarehouseInventoryGateway warehouseInventoryGateway;

    @InjectMocks
    private ListWarehouseInventoryUseCase useCase;

    private final WarehouseInventoryMapper mapper =
            Mappers.getMapper(WarehouseInventoryMapper.class);

    private Warehouse warehouse;
    private PageableIn pageInput;

    @BeforeEach
    void setUp() {
        warehouse = new Warehouse(WAREHOUSE_ID, true, null);
        pageInput = new PageableIn(0, 10, "id", PageSortDirection.ASC);
    }

    // ---------- helpers ----------

    private Product buildProduct(long id) {
        return new Product(id, "PT-00" + id, "test product-" + id, null,
                BigDecimal.valueOf(20.00), new HashMap<>(),
                ProductCategory.create("Test category"), true);
    }

    private WarehouseInventory buildInventory(long id, int stock, long productId) {
        return new WarehouseInventory(id, stock, warehouse,
                buildProduct(productId), new ArrayDeque<>());
    }

    private PageWrapper<WarehouseInventory> pageOf(
            List<WarehouseInventory> content, int page, int pageSize,
            long totalElements, int totalPages) {
        return new PageWrapper<>(content, page, pageSize, totalElements, totalPages);
    }

    // ---------- happy path ----------

    @Test
    void shouldReturnMappedInventoryPageWhenWarehouseExists() {
        WarehouseInventory first = buildInventory(1L, 20, 7L);
        WarehouseInventory second = buildInventory(2L, 5, 8L);

        when(warehouseGateway.existsById(WAREHOUSE_ID)).thenReturn(true);
        when(warehouseInventoryGateway.listWarehouseInventoryBy(WAREHOUSE_ID, pageInput))
                .thenReturn(pageOf(List.of(first, second), 0, 10, 2, 1));

        PageWrapper<WarehouseInventoryOut> result = useCase.execute(WAREHOUSE_ID, pageInput);

        assertEquals(2, result.content().size());
        assertEquals(mapper.toOut(first), result.content().get(0));
        assertEquals(mapper.toOut(second), result.content().get(1));
    }

    @Test
    void shouldKeepPaginationMetadata() {
        PageableIn thirdPage = new PageableIn(2, 5, "stock", PageSortDirection.DESC);

        when(warehouseGateway.existsById(WAREHOUSE_ID)).thenReturn(true);
        when(warehouseInventoryGateway.listWarehouseInventoryBy(WAREHOUSE_ID, thirdPage))
                .thenReturn(pageOf(List.of(buildInventory(11L, 3, 7L)), 2, 5, 11, 3));

        PageWrapper<WarehouseInventoryOut> result = useCase.execute(WAREHOUSE_ID, thirdPage);

        assertEquals(2, result.page());
        assertEquals(5, result.pageSize());
        assertEquals(11, result.totalElements());
        assertEquals(3, result.totalPages());
    }

    @Test
    void shouldReturnEmptyPageWhenWarehouseHasNoInventory() {
        when(warehouseGateway.existsById(WAREHOUSE_ID)).thenReturn(true);
        when(warehouseInventoryGateway.listWarehouseInventoryBy(WAREHOUSE_ID, pageInput))
                .thenReturn(pageOf(List.of(), 0, 10, 0, 0));

        PageWrapper<WarehouseInventoryOut> result = useCase.execute(WAREHOUSE_ID, pageInput);

        assertTrue(result.content().isEmpty());
        assertEquals(0, result.totalElements());
    }

    @Test
    void shouldPassTheWarehouseIdAndPageInputToTheGateway() {
        when(warehouseGateway.existsById(WAREHOUSE_ID)).thenReturn(true);
        when(warehouseInventoryGateway.listWarehouseInventoryBy(any(), any()))
                .thenReturn(pageOf(List.of(), 0, 10, 0, 0));

        useCase.execute(WAREHOUSE_ID, pageInput);

        verify(warehouseInventoryGateway).listWarehouseInventoryBy(WAREHOUSE_ID, pageInput);
    }

    // ---------- validation ----------

    @Test
    void shouldThrowNotFoundWhenWarehouseDoesNotExist() {
        when(warehouseGateway.existsById(WAREHOUSE_ID)).thenReturn(false);

        NotFoundException ex = assertThrows(NotFoundException.class,
                () -> useCase.execute(WAREHOUSE_ID, pageInput));

        assertTrue(ex.getMessage().contains(String.valueOf(WAREHOUSE_ID)));
        verifyNoInteractions(warehouseInventoryGateway);
    }

    @Test
    void shouldThrowWhenWarehouseIdIsNull() {
        assertThrows(IllegalArgumentException.class,
                () -> useCase.execute(null, pageInput));

        verifyNoInteractions(warehouseGateway, warehouseInventoryGateway);
    }

    @Test
    void shouldThrowWhenPageInputIsNull() {
        assertThrows(IllegalArgumentException.class,
                () -> useCase.execute(WAREHOUSE_ID, null));

        verifyNoInteractions(warehouseGateway, warehouseInventoryGateway);
    }
}
