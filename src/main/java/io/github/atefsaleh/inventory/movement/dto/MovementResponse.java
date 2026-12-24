package io.github.atefsaleh.inventory.movement.dto;

import java.time.Instant;

import io.github.atefsaleh.inventory.movement.MovementType;
import io.github.atefsaleh.inventory.movement.StockMovement;

public record MovementResponse(
        Long id,
        Long productId,
        MovementType type,
        int quantity,
        int balanceAfter,
        String note,
        Instant createdAt) {

    public static MovementResponse from(StockMovement movement) {
        return new MovementResponse(
                movement.getId(),
                movement.getProduct().getId(),
                movement.getType(),
                movement.getQuantity(),
                movement.getBalanceAfter(),
                movement.getNote(),
                movement.getCreatedAt());
    }
}
