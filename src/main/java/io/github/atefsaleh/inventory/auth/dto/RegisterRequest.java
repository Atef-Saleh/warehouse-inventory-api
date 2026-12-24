package io.github.atefsaleh.inventory.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.github.atefsaleh.inventory.common.validation.MaxUtf8Bytes;

/**
 * @param password at least 8 characters and at most 72 UTF-8 bytes: BCrypt rejects longer input,
 *                 and @Size alone counts characters, not bytes.
 */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8) @MaxUtf8Bytes(72) String password) {
}
