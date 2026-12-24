package io.github.atefsaleh.inventory.movement;

import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.atefsaleh.inventory.common.web.PageResponse;
import io.github.atefsaleh.inventory.common.web.SortValidator;
import io.github.atefsaleh.inventory.movement.dto.MovementRequest;
import io.github.atefsaleh.inventory.movement.dto.MovementResponse;
import io.github.atefsaleh.inventory.product.Product;
import io.github.atefsaleh.inventory.product.ProductService;

@Service
public class StockMovementService {

    static final Set<String> SORTABLE_FIELDS = Set.of("id", "type", "quantity", "createdAt");

    private final StockMovementRepository movements;
    private final ProductService productService;

    public StockMovementService(StockMovementRepository movements, ProductService productService) {
        this.movements = movements;
        this.productService = productService;
    }

    /**
     * Changes the stock and records the movement in ONE transaction: either both happen or neither.
     * If another request changed the same product meanwhile, the flush fails on the @Version check
     * (ObjectOptimisticLockingFailureException, answered with 409) and everything rolls back.
     */
    @Transactional
    public MovementResponse record(Long userId, Long warehouseId, Long productId, MovementRequest request) {
        Product product = productService.getOwnedProduct(userId, warehouseId, productId);

        int delta = request.type() == MovementType.IN ? request.quantity() : -request.quantity();
        product.changeStock(delta);

        StockMovement movement = new StockMovement(product, request.type(), request.quantity(), request.note());
        // Flushes the product UPDATE (with its version check) and the movement INSERT now,
        // so a conflict surfaces here rather than at commit.
        return MovementResponse.from(movements.saveAndFlush(movement));
    }

    @Transactional(readOnly = true)
    public PageResponse<MovementResponse> history(Long userId, Long warehouseId, Long productId, Pageable pageable) {
        SortValidator.validate(pageable, SORTABLE_FIELDS);
        productService.getOwnedProduct(userId, warehouseId, productId);
        return PageResponse.from(movements.findAllByProductId(productId, pageable), MovementResponse::from);
    }
}
