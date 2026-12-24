package io.github.atefsaleh.inventory.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import io.github.atefsaleh.inventory.common.exception.ConflictException;

/** Plain unit tests for the stock rule on the entity: no Spring, no database. */
class ProductStockTest {

    private static Product product(int minQuantity) {
        return new Product(null, "SKU-1", "Widget", null, Category.OTHER, minQuantity, BigDecimal.ONE);
    }

    @Test
    void inIncreasesAndOutDecreasesStock() {
        Product product = product(0);
        product.changeStock(10);
        product.changeStock(-3);
        assertThat(product.getQuantity()).isEqualTo(7);
    }

    @Test
    void outOfExactlyAllStockReachesZero() {
        Product product = product(0);
        product.changeStock(5);
        product.changeStock(-5);
        assertThat(product.getQuantity()).isZero();
    }

    @Test
    void outOfMoreThanAvailableIsRejectedAndStockIsUnchanged() {
        Product product = product(0);
        product.changeStock(2);

        assertThatThrownBy(() -> product.changeStock(-3))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessage("Insufficient stock for SKU SKU-1: requested 3, available 2");
        assertThat(product.getQuantity()).isEqualTo(2);
    }

    @Test
    void overflowBeyondIntRangeIsRejected() {
        Product product = product(0);
        product.changeStock(Integer.MAX_VALUE);

        assertThatThrownBy(() -> product.changeStock(1)).isInstanceOf(ConflictException.class);
        assertThat(product.getQuantity()).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void lowStockWhenAtOrBelowMinimum() {
        Product product = product(5);
        product.changeStock(5);
        assertThat(product.isLowStock()).isTrue();
        product.changeStock(1);
        assertThat(product.isLowStock()).isFalse();
    }
}
