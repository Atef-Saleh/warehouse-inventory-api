package io.github.atefsaleh.inventory.movement.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import io.github.atefsaleh.inventory.movement.MovementType;

/**
 * @param quantity always positive; the direction comes from {@code type}
 */
public record MovementRequest(
        @NotNull MovementType type,
        @NotNull @Positive @Max(1_000_000) Integer quantity,
        @Size(max = 500) String note) {
}
