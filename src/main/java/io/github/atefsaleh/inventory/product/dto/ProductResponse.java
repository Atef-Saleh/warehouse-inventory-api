package io.github.atefsaleh.inventory.product.dto;

import java.math.BigDecimal;
import java.time.Instant;

import io.github.atefsaleh.inventory.product.Category;
import io.github.atefsaleh.inventory.product.Product;

public record ProductResponse(
        Long id,
        Long warehouseId,
        String sku,
        String name,
        String description,
        Category category,
        int quantity,
        int minQuantity,
        boolean lowStock,
        BigDecimal unitPrice,
        Instant createdAt,
        Instant updatedAt) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getWarehouse().getId(), // reading the ID of a lazy proxy does not hit the database
                product.getSku(),
                product.getName(),
                product.getDescription(),
                product.getCategory(),
                product.getQuantity(),
                product.getMinQuantity(),
                product.isLowStock(),
                product.getUnitPrice(),
                product.getCreatedAt(),
                product.getUpdatedAt());
    }
}
