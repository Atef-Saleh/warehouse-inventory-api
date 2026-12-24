package io.github.atefsaleh.inventory.product.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import io.github.atefsaleh.inventory.product.Category;

/**
 * Optional query parameters for listing products, e.g.
 * {@code ?category=TOOLS&lowStock=true&minPrice=5&maxPrice=50&q=drill}. A null field means "no filter".
 *
 * @param q case-insensitive text searched in name and SKU
 */
public record ProductFilter(
        Category category,
        Boolean lowStock,
        @PositiveOrZero BigDecimal minPrice,
        @PositiveOrZero BigDecimal maxPrice,
        @Size(max = 100) String q) {

    @AssertTrue(message = "minPrice must not be greater than maxPrice")
    public boolean isPriceRangeValid() {
        return minPrice == null || maxPrice == null || minPrice.compareTo(maxPrice) <= 0;
    }
}
