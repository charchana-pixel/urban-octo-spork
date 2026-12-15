package com.learning.ExpenseTracker;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Date;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class JwtSecurityIntegrationTest extends AbstractIntegrationTest {

    private static final long HOUR = 3_600_000L;

    private SecretKey testKey() {
        return Keys.hmacShaKeyFor(TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8));
    }

    private void assertUnauthorized(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                                    String message) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value(message));
    }

    @Test
    void missingTokenReturns401Json() throws Exception {
        assertUnauthorized(get("/expenses"), "Authentication is required to access this resource.");
        assertUnauthorized(get("/expenses/summary"), "Authentication is required to access this resource.");
    }

    @Test
    void malformedTokenReturns401Json() throws Exception {
        assertUnauthorized(get("/expenses").header("Authorization", "Bearer not-a-jwt"),
                "Invalid JWT token.");
        assertUnauthorized(get("/expenses").header("Authorization", "Bearer a.b.c"),
                "Invalid JWT token.");
    }

    @Test
    void tokenSignedWithDifferentKeyReturns401Json() throws Exception {
        registerAndLogin("alice");

        byte[] other = new byte[48];
        new SecureRandom().nextBytes(other);
        String forged = Jwts.builder()
                .subject("alice")
                .expiration(new Date(System.currentTimeMillis() + HOUR))
                .signWith(Keys.hmacShaKeyFor(Base64.getEncoder().encode(other)))
                .compact();

        assertUnauthorized(get("/expenses").header("Authorization", "Bearer " + forged),
                "Invalid JWT token.");
    }

    @Test
    void unsignedTokenReturns401Json() throws Exception {
        registerAndLogin("alice");

        String unsigned = Jwts.builder()
                .subject("alice")
                .expiration(new Date(System.currentTimeMillis() + HOUR))
                .compact();

        assertUnauthorized(get("/expenses").header("Authorization", "Bearer " + unsigned),
                "Invalid JWT token.");
    }

    @Test
    void expiredTokenReturns401Json() throws Exception {
        registerAndLogin("alice");

        String expired = Jwts.builder()
                .subject("alice")
                .issuedAt(new Date(System.currentTimeMillis() - 2 * HOUR))
                .expiration(new Date(System.currentTimeMillis() - HOUR))
                .signWith(testKey())
                .compact();

        assertUnauthorized(get("/expenses").header("Authorization", "Bearer " + expired),
                "JWT token has expired.");
    }

    @Test
    void validTokenForDeletedUserReturns401Json() throws Exception {
        String token = registerAndLogin("alice");
        expenseRepository.deleteAll();
        userRepository.deleteAll();

        assertUnauthorized(get("/expenses").header("Authorization", "Bearer " + token),
                "Invalid JWT token.");
    }

    @Test
    void validTokenIsAccepted() throws Exception {
        String token = registerAndLogin("alice");

        mockMvc.perform(withToken(get("/expenses"), token))
                .andExpect(status().isOk());
    }

    @Test
    void httpBasicIsDisabled() throws Exception {
        registerAndLogin("alice");

        mockMvc.perform(get("/expenses")
                        .header("Authorization", "Basic "
                                + Base64.getEncoder().encodeToString(
                                ("alice:" + PASSWORD).getBytes(StandardCharsets.UTF_8))))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    void badTokenDoesNotBreakPublicEndpoints() throws Exception {
        registerAndLogin("alice");

        mockMvc.perform(post("/auth/login")
                        .header("Authorization", "Bearer garbage")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "alice", "password", PASSWORD))))
                .andExpect(status().isOk());
    }

    @Test
    void unknownRouteForAuthenticatedUserReturns404Json() throws Exception {
        String token = registerAndLogin("alice");

        mockMvc.perform(withToken(get("/does-not-exist"), token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
