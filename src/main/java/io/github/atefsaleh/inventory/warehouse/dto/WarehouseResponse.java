package io.github.atefsaleh.inventory.warehouse.dto;

import java.time.Instant;

import io.github.atefsaleh.inventory.warehouse.Warehouse;

public record WarehouseResponse(Long id, String name, String location, Instant createdAt, Instant updatedAt) {

    public static WarehouseResponse from(Warehouse warehouse) {
        return new WarehouseResponse(
                warehouse.getId(),
                warehouse.getName(),
                warehouse.getLocation(),
                warehouse.getCreatedAt(),
                warehouse.getUpdatedAt());
    }
}
