package io.github.atefsaleh.inventory.product.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.github.atefsaleh.inventory.product.Category;

/**
 * Body for create (POST) and full update (PUT). There is no "quantity" field:
 * stock is changed only through stock movements.
 */
public record ProductRequest(
        @NotBlank @Size(max = 50)
        @Pattern(regexp = "[A-Za-z0-9_-]+", message = "may contain only letters, digits, '-' and '_'")
        String sku,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 2000) String description,
        @NotNull Category category,
        @NotNull @PositiveOrZero Integer minQuantity,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal unitPrice) {
}
