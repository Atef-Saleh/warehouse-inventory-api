package io.github.atefsaleh.inventory.movement;

import jakarta.validation.Valid;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.SortDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.github.atefsaleh.inventory.auth.CurrentUser;
import io.github.atefsaleh.inventory.common.web.PageResponse;
import io.github.atefsaleh.inventory.movement.dto.MovementRequest;
import io.github.atefsaleh.inventory.movement.dto.MovementResponse;

@RestController
@RequestMapping("/api/warehouses/{warehouseId}/products/{productId}/movements")
public class StockMovementController {

    private final StockMovementService movementService;

    public StockMovementController(StockMovementService movementService) {
        this.movementService = movementService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MovementResponse record(@AuthenticationPrincipal Jwt jwt, @PathVariable Long warehouseId,
            @PathVariable Long productId, @Valid @RequestBody MovementRequest request) {
        return movementService.record(CurrentUser.id(jwt), warehouseId, productId, request);
    }

    /** Newest first by default; "id" breaks ties between movements created in the same instant. */
    @GetMapping
    public PageResponse<MovementResponse> history(@AuthenticationPrincipal Jwt jwt, @PathVariable Long warehouseId,
            @PathVariable Long productId,
            @PageableDefault(size = 20)
            @SortDefault.SortDefaults({
                    @SortDefault(sort = "createdAt", direction = Sort.Direction.DESC),
                    @SortDefault(sort = "id", direction = Sort.Direction.DESC)
            }) Pageable pageable) {
        return movementService.history(CurrentUser.id(jwt), warehouseId, productId, pageable);
    }
}
