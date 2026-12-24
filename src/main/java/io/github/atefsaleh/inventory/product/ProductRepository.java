package io.github.atefsaleh.inventory.product;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** JpaSpecificationExecutor adds findAll(Specification, Pageable), used for filtered search. */
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    /** Callers verify warehouse ownership first, so "product in an owned warehouse" means "owned product". */
    Optional<Product> findByIdAndWarehouseId(Long id, Long warehouseId);

    boolean existsByWarehouseIdAndSku(Long warehouseId, String sku);

    boolean existsByWarehouseIdAndSkuAndIdNot(Long warehouseId, String sku, Long id);
}
