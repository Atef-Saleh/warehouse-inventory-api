package io.github.atefsaleh.inventory.auth.dto;

import java.time.Instant;

import io.github.atefsaleh.inventory.user.User;

/** Public view of a user. Never includes the password hash. */
public record UserResponse(Long id, String email, Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getCreatedAt());
    }
}
