package com.arka.controller;

import com.arka.docs.CommonApiResponses;
import com.arka.exceptions.ErrorResponse;
import com.arka.inventory.ListWarehouseInventoryUseCase;
import com.arka.inventory.dto.WarehouseInventoryOut;
import com.arka.mappers.WarehouseInventoryRestMapper;
import com.arka.response.get.WarehouseInventoryResponse;
import com.arka.util.pagination.PageSortDirection;
import com.arka.util.pagination.PageWrapper;
import com.arka.util.pagination.PageableIn;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RequestMapping(path = "api/v1/warehouse-inventory")
@RestController
@RequiredArgsConstructor
@Tag(name = "Warehouse Inventory",
        description = "Operations for warehouses inventory and stock management")
public class WarehouseInventoryController {

    private final ListWarehouseInventoryUseCase listWarehouseInventoryUseCase;
    private final WarehouseInventoryRestMapper mapper;


    @Operation(
            summary = "List inventory for a warehouse",
            description = "Returns a paginated and sorted list of product inventory items for the specified warehouse ID."
    )
    @CommonApiResponses
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Warehouse inventory retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = WarehouseInventoryResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid pagination, sorting, or path parameter",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Warehouse not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            )
    })
    @GetMapping("/{warehouseId}")
    public ResponseEntity<PageWrapper<WarehouseInventoryResponse>> listInventory(

            @Parameter(example = "1")
            @PathVariable Long warehouseId,

            @Parameter(description = "Zero-based page index", example = "0")
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "Number of records per page", example = "20")
            @RequestParam(defaultValue = "20") int size,

            @Parameter(description = "Field name to sort by", example = "stock")
            @RequestParam(defaultValue = "stock") String sortBy,

            @Parameter(description = "Sort direction (ASC or DESC)", example = "ASC")
            @RequestParam(defaultValue = "ASC") PageSortDirection sortDirection
    ){

        PageWrapper<WarehouseInventoryOut> inventoryPageOut = listWarehouseInventoryUseCase.execute(
                warehouseId,
                new PageableIn(page, size, sortBy, sortDirection));

        return ResponseEntity.ok(inventoryPageOut.map(mapper::toResponse));
    }
}
