package com.arka.request;

import com.arka.exceptions.Required;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.util.Set;

public record UpdateOrderRequest(

        @Schema(description = "New notes. Omit to keep the current ones", example = "Specific case")
        String notes,

        @Valid
        @Schema(description = "Items to add, or whose quantity should change. Omit to leave items untouched")
        Set<Item> items
) {
        @JsonIgnore
        @Schema(hidden = true)
        @AssertTrue(message = "At least one of 'notes' or 'items' must be provided")
        public boolean isAnyFieldPresent() {
                return notes != null || (items != null && !items.isEmpty());
        }

        @Schema(name = "UpdateOrderItemRequest",
                description = "Add new items to the order or update the quantity of existing ones" )
        public record Item(
                @Required(field = "productId")
                @Schema(example = "3")
                Long productId,

                @Required(field = "quantity")
                @Min(value = 1, message = "Quantity must be at least 1")
                @Max(value = 10_000, message = "Quantity must be at most 10000")
                @Schema(example = "2")
                Integer quantity
        ){}
}
