package io.github.atefsaleh.inventory.product;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {

    /** Callers verify warehouse ownership first, so "product in an owned warehouse" means "owned product". */
    Optional<Product> findByIdAndWarehouseId(Long id, Long warehouseId);

    Page<Product> findAllByWarehouseId(Long warehouseId, Pageable pageable);

    boolean existsByWarehouseIdAndSku(Long warehouseId, String sku);

    boolean existsByWarehouseIdAndSkuAndIdNot(Long warehouseId, String sku, Long id);
}
