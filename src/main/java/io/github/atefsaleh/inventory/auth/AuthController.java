package io.github.atefsaleh.inventory.auth;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.github.atefsaleh.inventory.auth.dto.LoginRequest;
import io.github.atefsaleh.inventory.auth.dto.RegisterRequest;
import io.github.atefsaleh.inventory.auth.dto.TokenResponse;
import io.github.atefsaleh.inventory.auth.dto.UserResponse;

@RestController
@RequestMapping("/api/auth")
@SecurityRequirements // public endpoints: no token needed (overrides the global requirement in OpenApiConfig)
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
