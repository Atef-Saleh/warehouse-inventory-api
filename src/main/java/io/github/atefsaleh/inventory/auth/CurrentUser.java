package io.github.atefsaleh.inventory.auth;

import org.springframework.security.oauth2.jwt.Jwt;

/** Reads the authenticated user's ID from the token. Controllers get the Jwt via @AuthenticationPrincipal. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Long id(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
