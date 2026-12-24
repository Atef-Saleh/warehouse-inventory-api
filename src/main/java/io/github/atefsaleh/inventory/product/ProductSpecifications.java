package io.github.atefsaleh.inventory.product;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import io.github.atefsaleh.inventory.product.dto.ProductFilter;

/**
 * Builds the WHERE clause for product search from small, reusable pieces.
 * Each piece is a Specification (one predicate); only the filters the client sent are added.
 * Everything is parameterized by the Criteria API, so there is no SQL injection risk.
 */
final class ProductSpecifications {

    private ProductSpecifications() {
    }

    static Specification<Product> matching(Long warehouseId, ProductFilter filter) {
        List<Specification<Product>> specs = new ArrayList<>();
        specs.add(inWarehouse(warehouseId)); // always: this is also the ownership boundary
        if (filter.category() != null) {
            specs.add(hasCategory(filter.category()));
        }
        if (filter.lowStock() != null) {
            specs.add(filter.lowStock() ? lowStock() : notLowStock());
        }
        if (filter.minPrice() != null) {
            specs.add(priceAtLeast(filter.minPrice()));
        }
        if (filter.maxPrice() != null) {
            specs.add(priceAtMost(filter.maxPrice()));
        }
        if (filter.q() != null && !filter.q().isBlank()) {
            specs.add(nameOrSkuContains(filter.q()));
        }
        return Specification.allOf(specs);
    }

    static Specification<Product> inWarehouse(Long warehouseId) {
        return (root, query, cb) -> cb.equal(root.get("warehouse").get("id"), warehouseId);
    }

    static Specification<Product> hasCategory(Category category) {
        return (root, query, cb) -> cb.equal(root.get("category"), category);
    }

    /** Same rule as Product#isLowStock: quantity <= minQuantity. */
    static Specification<Product> lowStock() {
        return (root, query, cb) -> cb.le(root.get("quantity"), root.get("minQuantity"));
    }

    static Specification<Product> notLowStock() {
        return (root, query, cb) -> cb.gt(root.get("quantity"), root.get("minQuantity"));
    }

    static Specification<Product> priceAtLeast(BigDecimal min) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("unitPrice"), min);
    }

    static Specification<Product> priceAtMost(BigDecimal max) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("unitPrice"), max);
    }

    static Specification<Product> nameOrSkuContains(String text) {
        // Escape LIKE wildcards so "50%" searches for the literal text, not "50 followed by anything".
        String escaped = text.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        String pattern = "%" + escaped + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("name")), pattern, '\\'),
                cb.like(cb.lower(root.get("sku")), pattern, '\\'));
    }
}
