package com.arka.controller;

import com.arka.JwtService;
import com.arka.exceptions.NotFoundException;
import com.arka.inventory.ListWarehouseInventoryUseCase;
import com.arka.inventory.dto.WarehouseInventoryOut;
import com.arka.mappers.WarehouseInventoryRestMapperImpl;
import com.arka.util.pagination.PageSortDirection;
import com.arka.util.pagination.PageWrapper;
import com.arka.util.pagination.PageableIn;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = WarehouseInventoryController.class)   // adjust
@ActiveProfiles("test")
@Import({WarehouseInventoryRestMapperImpl.class,                // adjust
        JwtService.class})
class WarehouseInventoryControllerTest {

    private static final String BASE_URL = "/api/v1/warehouse-inventory";   // adjust
    private static final Long WAREHOUSE_ID = 3L;
    private static final String USER_EMAIL = "arka.admin@example.com";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private ListWarehouseInventoryUseCase listWarehouseInventoryUseCase;

    // ---------- helpers ----------

    private ResultActions getInventory(String pathAndQuery) throws Exception {
        return mockMvc.perform(get(BASE_URL + pathAndQuery)
                .with(jwt().jwt(builder -> builder.subject(USER_EMAIL))));
    }

    private PageWrapper<WarehouseInventoryOut> emptyPage(int page, int size) {
        return new PageWrapper<>(List.of(), page, size, 0, 0);
    }

    // ---------- 200 ----------

    @Test
    void shouldReturn200WithDefaultPaginationWhenNoParametersAreSent() throws Exception {
        when(listWarehouseInventoryUseCase.execute(eq(WAREHOUSE_ID), any()))
                .thenReturn(emptyPage(0, 20));

        getInventory("/" + WAREHOUSE_ID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.pageSize").value(20));

        // defaults: page 0, size 20, sorted by stock ascending
        verify(listWarehouseInventoryUseCase).execute(
                WAREHOUSE_ID, new PageableIn(0, 20, "stock", PageSortDirection.ASC));
    }

    @Test
    void shouldPassCustomPaginationAndSortingToTheUseCase() throws Exception {
        PageableIn expected = new PageableIn(2, 5, "id", PageSortDirection.DESC);

        when(listWarehouseInventoryUseCase.execute(WAREHOUSE_ID, expected))
                .thenReturn(new PageWrapper<>(List.of(), 2, 5, 11, 3));

        getInventory("/" + WAREHOUSE_ID + "?page=2&size=5&sortBy=id&sortDirection=DESC")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.pageSize").value(5))
                .andExpect(jsonPath("$.totalElements").value(11))
                .andExpect(jsonPath("$.totalPages").value(3));

        verify(listWarehouseInventoryUseCase).execute(WAREHOUSE_ID, expected);
    }

    @Test
    void shouldMapEachInventoryOutToAResponseItem() throws Exception {
        // A mock keeps this independent of the record's fields.
        WarehouseInventoryOut inventoryOut = mock(WarehouseInventoryOut.class);

        when(listWarehouseInventoryUseCase.execute(eq(WAREHOUSE_ID), any()))
                .thenReturn(new PageWrapper<>(List.of(inventoryOut), 0, 20, 1, 1));

        getInventory("/" + WAREHOUSE_ID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    // ---------- 404 ----------

    @Test
    void shouldReturn404WhenWarehouseDoesNotExist() throws Exception {
        when(listWarehouseInventoryUseCase.execute(eq(WAREHOUSE_ID), any()))
                .thenThrow(new NotFoundException("warehouse with id 3 not found"));

        getInventory("/" + WAREHOUSE_ID)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("warehouse with id 3 not found"));
    }

    // ---------- 400 ----------

    @Test
    void shouldReturn400WhenWarehouseIdIsNotANumber() throws Exception {
        getInventory("/abc")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message", containsString("warehouseId")));

        verifyNoInteractions(listWarehouseInventoryUseCase);
    }

    @Test
    void shouldReturn400WhenSortDirectionIsInvalid() throws Exception {
        getInventory("/" + WAREHOUSE_ID + "?sortDirection=SIDEWAYS")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message", containsString("sortDirection")));

        verifyNoInteractions(listWarehouseInventoryUseCase);
    }

    @Test
    void shouldReturn400WhenPageIsNotANumber() throws Exception {
        getInventory("/" + WAREHOUSE_ID + "?page=first")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("page")));

        verifyNoInteractions(listWarehouseInventoryUseCase);
    }

    @Test
    void shouldReturn400WhenSizeIsNotANumber() throws Exception {
        getInventory("/" + WAREHOUSE_ID + "?size=many")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("size")));

        verifyNoInteractions(listWarehouseInventoryUseCase);
    }
}
