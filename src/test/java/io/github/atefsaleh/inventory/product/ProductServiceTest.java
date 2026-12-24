package io.github.atefsaleh.inventory.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import io.github.atefsaleh.inventory.common.exception.ConflictException;
import io.github.atefsaleh.inventory.common.exception.ResourceNotFoundException;
import io.github.atefsaleh.inventory.product.dto.ProductRequest;
import io.github.atefsaleh.inventory.user.User;
import io.github.atefsaleh.inventory.warehouse.Warehouse;
import io.github.atefsaleh.inventory.warehouse.WarehouseService;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    private static final long USER = 1L;
    private static final long WAREHOUSE = 10L;

    @Mock
    ProductRepository products;
    @Mock
    WarehouseService warehouseService;
    @InjectMocks
    ProductService service;

    private final Warehouse warehouse = new Warehouse(new User("a@example.com", "hash"), "Main", null);

    private static ProductRequest request(String sku) {
        return new ProductRequest(sku, "Hammer", null, Category.TOOLS, 2, new BigDecimal("9.99"));
    }

    @Test
    void createNormalizesSkuAndStartsWithZeroStock() {
        when(warehouseService.getOwnedWarehouse(USER, WAREHOUSE)).thenReturn(warehouse);
        when(products.existsByWarehouseIdAndSku(WAREHOUSE, "HAM-1")).thenReturn(false);
        when(products.saveAndFlush(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = service.create(USER, WAREHOUSE, request("  ham-1 "));

        assertThat(response.sku()).isEqualTo("HAM-1");
        assertThat(response.quantity()).isZero();
        assertThat(response.lowStock()).isTrue();
    }

    @Test
    void createWithExistingSkuThrowsConflict() {
        when(warehouseService.getOwnedWarehouse(USER, WAREHOUSE)).thenReturn(warehouse);
        when(products.existsByWarehouseIdAndSku(WAREHOUSE, "HAM-1")).thenReturn(true);

        assertThatThrownBy(() -> service.create(USER, WAREHOUSE, request("ham-1")))
                .isInstanceOf(ConflictException.class);
        verify(products, never()).saveAndFlush(any());
    }

    @Test
    void productOutsideTheWarehouseIsNotFound() {
        when(products.findByIdAndWarehouseId(99L, WAREHOUSE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(USER, WAREHOUSE, 99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Product 99 not found");
    }
}
