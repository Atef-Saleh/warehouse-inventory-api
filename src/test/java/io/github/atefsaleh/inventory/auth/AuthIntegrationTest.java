package io.github.atefsaleh.inventory.auth;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Base64;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import io.github.atefsaleh.inventory.AbstractIntegrationTest;

class AuthIntegrationTest extends AbstractIntegrationTest {

    /** A path no controller handles: with a valid token it must get past security and reach 404. */
    private static final String PROTECTED_PATH = "/api/does-not-exist";

    @Autowired
    JwtEncoder jwtEncoder;

    @Autowired
    JwtProperties jwtProperties;

    @Nested
    class Register {

        @Test
        void returns201WithUserAndNoPassword() throws Exception {
            String email = uniqueEmail();
            register(email, PASSWORD)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").isNumber())
                    .andExpect(jsonPath("$.email").value(email))
                    .andExpect(jsonPath("$.createdAt").exists())
                    .andExpect(jsonPath("$.password").doesNotExist())
                    .andExpect(jsonPath("$.passwordHash").doesNotExist())
                    .andExpect(content().string(not(containsString(PASSWORD))));
        }

        @Test
        void duplicateEmailReturns409EvenWithDifferentCase() throws Exception {
            String email = uniqueEmail();
            register(email, PASSWORD).andExpect(status().isCreated());

            register(email.toUpperCase(), PASSWORD)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("Email is already registered"));
        }

        @Test
        void passwordOver72BytesReturns400EvenWhenUnder72Characters() throws Exception {
            // 40 Arabic letters = 40 characters but 80 bytes in UTF-8; BCrypt only accepts 72 bytes.
            String longInBytes = "ب".repeat(40);
            register(uniqueEmail(), longInBytes)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.password").value("must be at most 72 bytes in UTF-8"));
        }

        @Test
        void invalidInputReturns400WithFieldErrors() throws Exception {
            register("not-an-email", "short")
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.errors.email").exists())
                    .andExpect(jsonPath("$.errors.password").exists());
        }
    }

    @Nested
    class Login {

        @Test
        void validCredentialsReturnBearerToken() throws Exception {
            String email = uniqueEmail();
            register(email, PASSWORD).andExpect(status().isCreated());

            login(email, PASSWORD)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").isString())
                    .andExpect(jsonPath("$.tokenType").value("Bearer"))
                    .andExpect(jsonPath("$.expiresIn").value(900));
        }

        @Test
        void emailIsCaseInsensitive() throws Exception {
            String email = uniqueEmail();
            register(email, PASSWORD).andExpect(status().isCreated());

            login("  " + email.toUpperCase() + " ", PASSWORD).andExpect(status().isOk());
        }

        @Test
        void wrongPasswordReturns401() throws Exception {
            String email = uniqueEmail();
            register(email, PASSWORD).andExpect(status().isCreated());

            login(email, "WrongPassword1!")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("Invalid email or password"));
        }

        @Test
        void overlongPasswordReturns401NotServerError() throws Exception {
            String email = uniqueEmail();
            register(email, PASSWORD).andExpect(status().isCreated());

            login(email, "x".repeat(200))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("Invalid email or password"));
        }

        @Test
        void unknownEmailReturnsSame401AsWrongPassword() throws Exception {
            login(uniqueEmail(), PASSWORD)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("Invalid email or password"));
        }
    }

    @Nested
    class ProtectedEndpoints {

        @Test
        void noTokenReturns401ProblemJson() throws Exception {
            mockMvc.perform(get(PROTECTED_PATH))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.detail").value("Authentication is required"))
                    .andExpect(jsonPath("$.instance").value(PROTECTED_PATH));
        }

        @Test
        void malformedTokenReturns401() throws Exception {
            mockMvc.perform(get(PROTECTED_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("Invalid or expired token"));
        }

        @Test
        void expiredTokenReturns401() throws Exception {
            Instant past = Instant.now().minusSeconds(3600);
            String token = sign(jwtEncoder, claims("1", past, past.plusSeconds(60), jwtProperties.issuer()));

            mockMvc.perform(get(PROTECTED_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("Invalid or expired token"));
        }

        @Test
        void tokenSignedWithAnotherKeyReturns401() throws Exception {
            byte[] otherKey = Base64.getDecoder().decode("b3RoZXIta2V5LW90aGVyLWtleS1vdGhlci1rZXktMzI=");
            JwtEncoder attackerEncoder = NimbusJwtEncoder
                    .withSecretKey(new SecretKeySpec(otherKey, "HmacSHA256")).build();
            Instant now = Instant.now();
            String token = sign(attackerEncoder, claims("1", now, now.plusSeconds(600), jwtProperties.issuer()));

            mockMvc.perform(get(PROTECTED_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void tokenFromAnotherIssuerReturns401() throws Exception {
            Instant now = Instant.now();
            String token = sign(jwtEncoder, claims("1", now, now.plusSeconds(600), "someone-else"));

            mockMvc.perform(get(PROTECTED_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void validTokenPassesSecurity() throws Exception {
            mockMvc.perform(get(PROTECTED_PATH).header(HttpHeaders.AUTHORIZATION, newUserToken()))
                    .andExpect(status().isNotFound());
        }

        private static JwtClaimsSet claims(String subject, Instant issuedAt, Instant expiresAt, String issuer) {
            return JwtClaimsSet.builder()
                    .subject(subject).issuer(issuer).issuedAt(issuedAt).expiresAt(expiresAt).build();
        }

        private static String sign(JwtEncoder encoder, JwtClaimsSet claims) {
            JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
            return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        }
    }
}
