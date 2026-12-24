package io.github.atefsaleh.inventory.warehouse.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body for create (POST) and full update (PUT). */
public record WarehouseRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 200) String location) {
}
