package io.github.atefsaleh.inventory.product;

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
import org.springframework.web.bind.annotation.ModelAttribute;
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
import io.github.atefsaleh.inventory.product.dto.ProductFilter;
import io.github.atefsaleh.inventory.product.dto.ProductRequest;
import io.github.atefsaleh.inventory.product.dto.ProductResponse;

@RestController
@RequestMapping("/api/warehouses/{warehouseId}/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /** Filters come from query parameters, e.g. ?category=TOOLS&lowStock=true&minPrice=5&q=drill */
    @GetMapping
    public PageResponse<ProductResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long warehouseId,
            @Valid @ModelAttribute ProductFilter filter,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return productService.list(CurrentUser.id(jwt), warehouseId, filter, pageable);
    }

    @GetMapping("/{productId}")
    public ProductResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long warehouseId,
            @PathVariable Long productId) {
        return productService.get(CurrentUser.id(jwt), warehouseId, productId);
    }

    @PostMapping
    public ResponseEntity<ProductResponse> create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long warehouseId,
            @Valid @RequestBody ProductRequest request) {
        ProductResponse created = productService.create(CurrentUser.id(jwt), warehouseId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{productId}")
    public ProductResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long warehouseId,
            @PathVariable Long productId, @Valid @RequestBody ProductRequest request) {
        return productService.update(CurrentUser.id(jwt), warehouseId, productId, request);
    }

    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long warehouseId,
            @PathVariable Long productId) {
        productService.delete(CurrentUser.id(jwt), warehouseId, productId);
    }
}
