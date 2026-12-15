package com.learning.ExpenseTracker.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StartupSafetyCheckTest {

    private static final String STRONG_SECRET = "Q3n8vL0pZr6TfY2wXk9sBd4hJm7cRa1uEi5oGq8tNy0=";
    private static final String DB_PASSWORD = "db-password-value-123";

    private static MockEnvironment validProd() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("spring.datasource.url", "jdbc:postgresql://ep-x.neon.tech/fintrack?sslmode=require");
        env.setProperty("spring.datasource.username", "fintrack_owner");
        env.setProperty("spring.datasource.password", DB_PASSWORD);
        env.setProperty("jwt.secret", STRONG_SECRET);
        env.setProperty("app.cors.allowed-origins", "https://fintrack.vercel.app");
        return env;
    }

    @Test
    void validProductionConfigurationPasses() {
        assertThat(StartupSafetyCheck.validate(validProd())).isEmpty();
    }

    @Test
    void missingProductionSettingsAreAllReported() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThat(StartupSafetyCheck.validate(env)).containsExactlyInAnyOrder(
                "DB_URL is required.",
                "DB_USERNAME is required.",
                "DB_PASSWORD is required.",
                "JWT_SECRET is required.",
                "CORS_ALLOWED_ORIGINS is required (e.g. https://your-app.vercel.app).");
    }

    @Test
    void startupFailsWithoutRevealingSecretValues() {
        MockEnvironment env = validProd();
        env.setProperty("jwt.secret", "short-secret");
        StartupSafetyCheck check = new StartupSafetyCheck();

        assertThatThrownBy(() -> check.postProcessEnvironment(env, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET is too weak")
                .hasMessageNotContaining("short-secret")
                .hasMessageNotContaining(DB_PASSWORD);
    }

    @Test
    void databaseUrlMustBePostgresWithTls() {
        MockEnvironment env = validProd();
        env.setProperty("spring.datasource.url", "jdbc:postgresql://ep-x.neon.tech/fintrack");
        assertThat(StartupSafetyCheck.validate(env)).containsExactly("DB_URL must enforce TLS (add ?sslmode=require).");

        env.setProperty("spring.datasource.url", "jdbc:h2:mem:x?sslmode=require");
        assertThat(StartupSafetyCheck.validate(env))
                .containsExactly("DB_URL must be a PostgreSQL JDBC URL (jdbc:postgresql://...).");

        env.setProperty("spring.datasource.url", "jdbc:postgresql://h/db?sslmode=disable");
        assertThat(StartupSafetyCheck.validate(env)).hasSize(1);
    }

    @Test
    void weakOrPlaceholderJwtSecretsAreRejected() {
        assertThat(StartupSafetyCheck.isStrongSecret("a".repeat(64))).isFalse();
        assertThat(StartupSafetyCheck.isStrongSecret("replace-with-a-long-random-value-0123456789")).isFalse();
        assertThat(StartupSafetyCheck.isStrongSecret("Ab1!".repeat(4))).isFalse();
        assertThat(StartupSafetyCheck.isStrongSecret(STRONG_SECRET)).isTrue();
    }

    @Test
    void corsMustListExactHttpsOrigins() {
        for (String origins : List.of("*", "https://*.vercel.app", "http://fintrack.vercel.app", "https://fintrack.vercel.app/")) {
            MockEnvironment env = validProd();
            env.setProperty("app.cors.allowed-origins", origins);
            assertThat(StartupSafetyCheck.validate(env)).as(origins).hasSize(1);
        }
        MockEnvironment env = validProd();
        env.setProperty("app.cors.allowed-origins", "https://fintrack.vercel.app, https://www.example.com");
        assertThat(StartupSafetyCheck.validate(env)).isEmpty();
    }

    @Test
    void prodCannotBeCombinedWithDevOrTest() {
        MockEnvironment env = validProd();
        env.setActiveProfiles("prod", "dev");
        assertThat(StartupSafetyCheck.validate(env))
                .contains("The prod profile cannot be combined with the dev or test profile.");
    }

    @Test
    void devProfileIsRefusedOnRender() {
        MockEnvironment env = new MockEnvironment();
        env.setDefaultProfiles("dev"); // what happens when SPRING_PROFILES_ACTIVE is forgotten
        env.setProperty("RENDER", "true");
        assertThat(StartupSafetyCheck.validate(env)).containsExactly(
                "The dev profile must not run on a hosting platform. Set SPRING_PROFILES_ACTIVE=prod.");
    }

    @Test
    void localDevAndTestProfilesNeedNoProductionSettings() {
        MockEnvironment dev = new MockEnvironment();
        dev.setDefaultProfiles("dev");
        MockEnvironment test = new MockEnvironment();
        test.setActiveProfiles("test");

        assertThat(StartupSafetyCheck.validate(dev)).isEmpty();
        assertThat(StartupSafetyCheck.validate(test)).isEmpty();
    }
}
