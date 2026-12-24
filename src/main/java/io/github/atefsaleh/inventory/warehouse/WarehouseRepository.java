package io.github.atefsaleh.inventory.warehouse;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WarehouseRepository extends JpaRepository<Warehouse, Long> {

    /**
     * The ownership check lives in the query itself: another user's warehouse
     * is simply "not found", there is no way to load it by ID alone.
     */
    Optional<Warehouse> findByIdAndOwnerId(Long id, Long ownerId);

    Page<Warehouse> findAllByOwnerId(Long ownerId, Pageable pageable);
}
