package io.github.atefsaleh.inventory.auth;

import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.atefsaleh.inventory.auth.dto.LoginRequest;
import io.github.atefsaleh.inventory.auth.dto.RegisterRequest;
import io.github.atefsaleh.inventory.auth.dto.TokenResponse;
import io.github.atefsaleh.inventory.auth.dto.UserResponse;
import io.github.atefsaleh.inventory.common.exception.ConflictException;
import io.github.atefsaleh.inventory.common.exception.ConstraintViolations;
import io.github.atefsaleh.inventory.user.User;
import io.github.atefsaleh.inventory.user.UserRepository;

@Service
public class AuthService {

    /** Same message for "unknown email" and "wrong password", so attackers cannot discover which emails exist. */
    static final String INVALID_CREDENTIALS = "Invalid email or password";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    /** Hash of a random value, compared against when the email is unknown so both paths take similar time. */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (users.existsByEmail(email)) {
            throw new ConflictException("Email is already registered");
        }
        try {
            User saved = users.saveAndFlush(new User(email, passwordEncoder.encode(request.password())));
            return UserResponse.from(saved);
        } catch (DataIntegrityViolationException e) {
            // Two requests registered the same email at the same moment; the UNIQUE constraint caught it.
            if (ConstraintViolations.isViolationOf(e, "uk_users_email")) {
                throw new ConflictException("Email is already registered");
            }
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest request) {
        User user = users.findByEmail(normalize(request.email())).orElse(null);
        if (user == null) {
            passwordEncoder.matches(request.password(), dummyHash);
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }
        return jwtService.issueToken(user);
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
