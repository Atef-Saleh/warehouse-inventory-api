package io.github.atefsaleh.inventory.warehouse;

import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.atefsaleh.inventory.common.exception.ResourceNotFoundException;
import io.github.atefsaleh.inventory.common.web.PageResponse;
import io.github.atefsaleh.inventory.common.web.SortValidator;
import io.github.atefsaleh.inventory.user.UserRepository;
import io.github.atefsaleh.inventory.warehouse.dto.WarehouseRequest;
import io.github.atefsaleh.inventory.warehouse.dto.WarehouseResponse;

@Service
public class WarehouseService {

    static final Set<String> SORTABLE_FIELDS = Set.of("id", "name", "location", "createdAt", "updatedAt");

    private final WarehouseRepository warehouses;
    private final UserRepository users;

    public WarehouseService(WarehouseRepository warehouses, UserRepository users) {
        this.warehouses = warehouses;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public PageResponse<WarehouseResponse> list(Long userId, Pageable pageable) {
        SortValidator.validate(pageable, SORTABLE_FIELDS);
        return PageResponse.from(warehouses.findAllByOwnerId(userId, pageable), WarehouseResponse::from);
    }

    @Transactional(readOnly = true)
    public WarehouseResponse get(Long userId, Long warehouseId) {
        return WarehouseResponse.from(getOwnedWarehouse(userId, warehouseId));
    }

    @Transactional
    public WarehouseResponse create(Long userId, WarehouseRequest request) {
        // getReferenceById returns a proxy without a SELECT: we only need the foreign key.
        Warehouse warehouse = new Warehouse(users.getReferenceById(userId), request.name(), request.location());
        return WarehouseResponse.from(warehouses.saveAndFlush(warehouse));
    }

    @Transactional
    public WarehouseResponse update(Long userId, Long warehouseId, WarehouseRequest request) {
        Warehouse warehouse = getOwnedWarehouse(userId, warehouseId);
        warehouse.update(request.name(), request.location());
        // flush so @PreUpdate sets updatedAt before we build the response
        warehouses.flush();
        return WarehouseResponse.from(warehouse);
    }

    @Transactional
    public void delete(Long userId, Long warehouseId) {
        warehouses.delete(getOwnedWarehouse(userId, warehouseId));
    }

    /**
     * Loads a warehouse only if it belongs to the user. Other services (products, movements)
     * call this first, so ownership is checked in one place.
     */
    @Transactional(readOnly = true)
    public Warehouse getOwnedWarehouse(Long userId, Long warehouseId) {
        return warehouses.findByIdAndOwnerId(warehouseId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse", warehouseId));
    }
}
