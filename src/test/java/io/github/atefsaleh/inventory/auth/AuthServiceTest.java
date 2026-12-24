package io.github.atefsaleh.inventory.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.util.Optional;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import io.github.atefsaleh.inventory.auth.dto.LoginRequest;
import io.github.atefsaleh.inventory.auth.dto.RegisterRequest;
import io.github.atefsaleh.inventory.auth.dto.TokenResponse;
import io.github.atefsaleh.inventory.common.exception.ConflictException;
import io.github.atefsaleh.inventory.user.User;
import io.github.atefsaleh.inventory.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    UserRepository users;
    @Mock
    PasswordEncoder passwordEncoder;
    @Mock
    JwtService jwtService;

    AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(users, passwordEncoder, jwtService);
    }

    @Test
    void registerNormalizesEmailAndStoresOnlyTheHash() {
        when(users.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123!")).thenReturn("bcrypt-hash");
        when(users.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        authService.register(new RegisterRequest("  Alice@Example.COM ", "Password123!"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("alice@example.com");
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("bcrypt-hash");
    }

    @Test
    void registerWithExistingEmailThrowsConflict() {
        when(users.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("alice@example.com", "Password123!")))
                .isInstanceOf(ConflictException.class);
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void registerRaceCaughtByUniqueConstraintThrowsConflict() {
        when(users.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("bcrypt-hash");
        var dbError = new ConstraintViolationException("duplicate key", new SQLException(), "uk_users_email");
        when(users.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("dup", dbError));

        assertThatThrownBy(() -> authService.register(new RegisterRequest("alice@example.com", "Password123!")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void registerDoesNotHideOtherDatabaseErrorsAsConflict() {
        when(users.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("bcrypt-hash");
        var dbError = new ConstraintViolationException("other", new SQLException(), "some_other_constraint");
        when(users.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("x", dbError));

        assertThatThrownBy(() -> authService.register(new RegisterRequest("alice@example.com", "Password123!")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void loginWithCorrectPasswordReturnsToken() {
        User user = new User("alice@example.com", "bcrypt-hash");
        TokenResponse token = TokenResponse.bearer("jwt", 3600);
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password123!", "bcrypt-hash")).thenReturn(true);
        when(jwtService.issueToken(user)).thenReturn(token);

        assertThat(authService.login(new LoginRequest("Alice@example.com", "Password123!"))).isEqualTo(token);
    }

    @Test
    void loginWithWrongPasswordThrowsBadCredentials() {
        User user = new User("alice@example.com", "bcrypt-hash");
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "bcrypt-hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice@example.com", "wrong")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS);
        verify(jwtService, never()).issueToken(any());
    }

    @Test
    void loginWithUnknownEmailStillChecksAPasswordAndThrowsSameError() {
        when(users.findByEmail("ghost@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("ghost@example.com", "Password123!")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS);
        // A dummy comparison runs so the response time does not reveal that the email is unknown.
        verify(passwordEncoder).matches(any(), any());
    }
}
