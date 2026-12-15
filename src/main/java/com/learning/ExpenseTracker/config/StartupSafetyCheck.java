package com.learning.ExpenseTracker.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Fails startup before any bean (data source, Flyway, seeders) is created when the profile setup or the
 * production configuration is unsafe. Messages name the offending setting but never include its value.
 * Registered in META-INF/spring.factories.
 */
public class StartupSafetyCheck implements EnvironmentPostProcessor, Ordered {

    static final int MIN_JWT_SECRET_BYTES = 32;
    static final int MIN_JWT_SECRET_DISTINCT_CHARS = 12;
    private static final List<String> PLACEHOLDER_HINTS =
            List.of("changeme", "change-me", "change_me", "replace", "placeholder", "example", "your-", "your_");
    private static final Pattern SSL_MODE = Pattern.compile("[?&]sslmode=(require|verify-ca|verify-full)(&|$)");

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        List<String> problems = validate(environment);
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Unsafe configuration, refusing to start:\n - "
                    + String.join("\n - ", problems));
        }
    }

    static List<String> validate(Environment env) {
        List<String> problems = new ArrayList<>();
        boolean prod = env.acceptsProfiles(Profiles.of("prod"));
        boolean dev = env.acceptsProfiles(Profiles.of("dev"));
        boolean test = env.acceptsProfiles(Profiles.of("test"));

        if (prod && (dev || test)) {
            problems.add("The prod profile cannot be combined with the dev or test profile.");
        }
        // Render sets RENDER=true for every service; the dev profile (H2, demo accounts) must never run there.
        if (dev && !prod && isSet(env, "RENDER")) {
            problems.add("The dev profile must not run on a hosting platform. Set SPRING_PROFILES_ACTIVE=prod.");
        }
        if (prod) {
            validateProduction(env, problems);
        }
        return problems;
    }

    private static void validateProduction(Environment env, List<String> problems) {
        String url = property(env, "spring.datasource.url");
        if (url.isBlank()) {
            problems.add("DB_URL is required.");
        } else {
            if (!url.startsWith("jdbc:postgresql://")) {
                problems.add("DB_URL must be a PostgreSQL JDBC URL (jdbc:postgresql://...).");
            }
            if (!SSL_MODE.matcher(url).find()) {
                problems.add("DB_URL must enforce TLS (add ?sslmode=require).");
            }
        }
        if (property(env, "spring.datasource.username").isBlank()) {
            problems.add("DB_USERNAME is required.");
        }
        if (property(env, "spring.datasource.password").isBlank()) {
            problems.add("DB_PASSWORD is required.");
        }

        String secret = property(env, "jwt.secret");
        if (secret.isBlank()) {
            problems.add("JWT_SECRET is required.");
        } else if (!isStrongSecret(secret)) {
            problems.add("JWT_SECRET is too weak: use at least " + MIN_JWT_SECRET_BYTES
                    + " random characters (e.g. `openssl rand -base64 48`), not a placeholder.");
        }

        List<String> origins = Arrays.stream(property(env, "app.cors.allowed-origins").split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
        if (origins.isEmpty()) {
            problems.add("CORS_ALLOWED_ORIGINS is required (e.g. https://your-app.vercel.app).");
        }
        for (String origin : origins) {
            if (origin.contains("*")) {
                problems.add("CORS_ALLOWED_ORIGINS must list exact origins; wildcards are not allowed.");
            } else if (!origin.startsWith("https://") || origin.endsWith("/")) {
                problems.add("CORS_ALLOWED_ORIGINS entries must be https:// origins without a trailing slash.");
            }
        }
    }

    static boolean isStrongSecret(String secret) {
        if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_JWT_SECRET_BYTES) {
            return false;
        }
        if (secret.chars().distinct().count() < MIN_JWT_SECRET_DISTINCT_CHARS) {
            return false;
        }
        String lower = secret.toLowerCase(Locale.ROOT);
        return PLACEHOLDER_HINTS.stream().noneMatch(lower::contains);
    }

    private static boolean isSet(Environment env, String key) {
        return !property(env, key).isBlank();
    }

    /** Resolved value or "" when missing/unresolvable. */
    private static String property(Environment env, String key) {
        try {
            String value = env.getProperty(key);
            return value == null ? "" : value.trim();
        } catch (IllegalArgumentException unresolvablePlaceholder) {
            return "";
        }
    }

    @Override
    public int getOrder() {
        // After ConfigDataEnvironmentPostProcessor so profiles and application-*.properties are loaded
        return Ordered.LOWEST_PRECEDENCE;
    }
}
