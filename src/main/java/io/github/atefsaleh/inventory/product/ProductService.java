package io.github.atefsaleh.inventory.product;

import java.util.Locale;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.atefsaleh.inventory.common.exception.ConflictException;
import io.github.atefsaleh.inventory.common.exception.ConstraintViolations;
import io.github.atefsaleh.inventory.common.exception.ResourceNotFoundException;
import io.github.atefsaleh.inventory.common.web.PageResponse;
import io.github.atefsaleh.inventory.common.web.SortValidator;
import io.github.atefsaleh.inventory.product.dto.ProductFilter;
import io.github.atefsaleh.inventory.product.dto.ProductRequest;
import io.github.atefsaleh.inventory.product.dto.ProductResponse;
import io.github.atefsaleh.inventory.warehouse.Warehouse;
import io.github.atefsaleh.inventory.warehouse.WarehouseService;

@Service
public class ProductService {

    static final Set<String> SORTABLE_FIELDS =
            Set.of("id", "sku", "name", "category", "quantity", "unitPrice", "createdAt", "updatedAt");

    private final ProductRepository products;
    private final WarehouseService warehouseService;

    public ProductService(ProductRepository products, WarehouseService warehouseService) {
        this.products = products;
        this.warehouseService = warehouseService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> list(Long userId, Long warehouseId, ProductFilter filter, Pageable pageable) {
        SortValidator.validate(pageable, SORTABLE_FIELDS);
        warehouseService.getOwnedWarehouse(userId, warehouseId);
        return PageResponse.from(
                products.findAll(ProductSpecifications.matching(warehouseId, filter), pageable),
                ProductResponse::from);
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long userId, Long warehouseId, Long productId) {
        return ProductResponse.from(getOwnedProduct(userId, warehouseId, productId));
    }

    @Transactional
    public ProductResponse create(Long userId, Long warehouseId, ProductRequest request) {
        Warehouse warehouse = warehouseService.getOwnedWarehouse(userId, warehouseId);
        String sku = normalizeSku(request.sku());
        if (products.existsByWarehouseIdAndSku(warehouseId, sku)) {
            throw duplicateSku(sku);
        }
        Product product = new Product(warehouse, sku, request.name(), request.description(),
                request.category(), request.minQuantity(), request.unitPrice());
        return ProductResponse.from(saveAndFlush(product, sku));
    }

    @Transactional
    public ProductResponse update(Long userId, Long warehouseId, Long productId, ProductRequest request) {
        Product product = getOwnedProduct(userId, warehouseId, productId);
        String sku = normalizeSku(request.sku());
        if (products.existsByWarehouseIdAndSkuAndIdNot(warehouseId, sku, productId)) {
            throw duplicateSku(sku);
        }
        product.update(sku, request.name(), request.description(),
                request.category(), request.minQuantity(), request.unitPrice());
        return ProductResponse.from(saveAndFlush(product, sku));
    }

    @Transactional
    public void delete(Long userId, Long warehouseId, Long productId) {
        products.delete(getOwnedProduct(userId, warehouseId, productId));
    }

    /** Ownership: the warehouse must be the user's, and the product must be in that warehouse. */
    @Transactional(readOnly = true)
    public Product getOwnedProduct(Long userId, Long warehouseId, Long productId) {
        warehouseService.getOwnedWarehouse(userId, warehouseId);
        return products.findByIdAndWarehouseId(productId, warehouseId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", productId));
    }

    private Product saveAndFlush(Product product, String sku) {
        try {
            return products.saveAndFlush(product);
        } catch (DataIntegrityViolationException e) {
            // Another request used the same SKU between our check and the insert; the UNIQUE constraint caught it.
            if (ConstraintViolations.isViolationOf(e, "uk_products_warehouse_sku")) {
                throw duplicateSku(sku);
            }
            throw e;
        }
    }

    private static String normalizeSku(String sku) {
        return sku.trim().toUpperCase(Locale.ROOT);
    }

    private static ConflictException duplicateSku(String sku) {
        return new ConflictException("SKU " + sku + " already exists in this warehouse");
    }
}
