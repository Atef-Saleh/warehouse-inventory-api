package io.github.atefsaleh.inventory.warehouse;

import java.net.URI;

import jakarta.validation.Valid;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import io.github.atefsaleh.inventory.auth.CurrentUser;
import io.github.atefsaleh.inventory.common.web.PageResponse;
import io.github.atefsaleh.inventory.warehouse.dto.WarehouseRequest;
import io.github.atefsaleh.inventory.warehouse.dto.WarehouseResponse;

@RestController
@RequestMapping("/api/warehouses")
public class WarehouseController {

    private final WarehouseService warehouseService;

    public WarehouseController(WarehouseService warehouseService) {
        this.warehouseService = warehouseService;
    }

    @GetMapping
    public PageResponse<WarehouseResponse> list(@AuthenticationPrincipal Jwt jwt,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return warehouseService.list(CurrentUser.id(jwt), pageable);
    }

    @GetMapping("/{warehouseId}")
    public WarehouseResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long warehouseId) {
        return warehouseService.get(CurrentUser.id(jwt), warehouseId);
    }

    @PostMapping
    public ResponseEntity<WarehouseResponse> create(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody WarehouseRequest request) {
        WarehouseResponse created = warehouseService.create(CurrentUser.id(jwt), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{warehouseId}")
    public WarehouseResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long warehouseId,
            @Valid @RequestBody WarehouseRequest request) {
        return warehouseService.update(CurrentUser.id(jwt), warehouseId, request);
    }

    @DeleteMapping("/{warehouseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long warehouseId) {
        warehouseService.delete(CurrentUser.id(jwt), warehouseId);
    }
}
