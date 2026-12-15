package com.learning.ExpenseTracker.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Date;

@Service
public class JwtService {

    private static final Logger logger =
            LoggerFactory.getLogger(JwtService.class);

    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey signingKey;
    private final long jwtExpiration;

    public JwtService(Environment environment,
                      @Value("${jwt.secret:}") String configuredSecret,
                      @Value("${jwt.expiration}") long jwtExpiration,
                      @Value("${jwt.dev-key-file:.local/dev-jwt.key}") String devKeyFile) {

        this.jwtExpiration = jwtExpiration;
        this.signingKey = Keys.hmacShaKeyFor(
                resolveSecret(environment, configuredSecret, devKeyFile)
                        .getBytes(StandardCharsets.UTF_8));
    }

    private static String resolveSecret(Environment environment,
                                        String configuredSecret,
                                        String devKeyFile) {

        if (configuredSecret != null && !configuredSecret.isBlank()) {
            if (configuredSecret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
                throw new IllegalStateException(
                        "JWT_SECRET must be at least " + MIN_SECRET_BYTES + " characters long.");
            }
            return configuredSecret;
        }

        if (environment.acceptsProfiles(Profiles.of("dev"))) {
            return loadOrCreateDevKey(Path.of(devKeyFile));
        }

        if (environment.acceptsProfiles(Profiles.of("test"))) {
            return randomKey(); // in-memory, discarded when the context closes
        }

        throw new IllegalStateException(
                "JWT_SECRET environment variable must be configured (min "
                        + MIN_SECRET_BYTES + " characters).");
    }

    /** Dev only: a random key persisted outside Git so tokens survive restarts. */
    private static String loadOrCreateDevKey(Path file) {
        try {
            if (Files.exists(file)) {
                String existing = Files.readString(file).trim();
                if (existing.getBytes(StandardCharsets.UTF_8).length >= MIN_SECRET_BYTES) {
                    return existing;
                }
            }
            String key = randomKey();
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Files.writeString(file, key);
            logger.info("Generated development-only JWT signing key at {}", file);
            return key;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read/write dev JWT key file " + file, e);
        }
    }

    private static String randomKey() {
        byte[] bytes = new byte[48];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    public String generateToken(UserDetails userDetails) {

        return Jwts.builder()
                .subject(userDetails.getUsername())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtExpiration))
                .signWith(signingKey)
                .compact();
    }

    /** Throws io.jsonwebtoken.JwtException (e.g. ExpiredJwtException) if the token is invalid. */
    private Claims extractAllClaims(String token) {

        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractUsername(String token) {
        return extractAllClaims(token).getSubject();
    }

    public Date extractExpiration(String token) {
        return extractAllClaims(token).getExpiration();
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {

        Claims claims = extractAllClaims(token);

        return userDetails.getUsername().equals(claims.getSubject())
                && claims.getExpiration().after(new Date());
    }
}
