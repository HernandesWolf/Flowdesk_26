package com.flowdesk.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

/** Pure unit tests: no Spring context, no Docker. */
class SecurityStartupValidatorTest {

    private static final String STRONG_SECRET = "kX9f2mQ7pL4vR8sT1wY6zA3bC5dE0gH2jK4mN6pQ8rS";
    private static final String STRONG_DB_PASSWORD = "correct-horse-battery-staple-42";
    private static final String KNOWN_DEV_SECRET = "dev-only-known-development-secret-change-me-0123456789";

    @Test
    void failsOutsideDevWhenJwtSecretIsAbsent() {
        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> SecurityStartupValidator.validate(Set.of(), null, STRONG_DB_PASSWORD));
        assertTrue(ex.getMessage().contains("JWT_SECRET is required"));
        assertThrows(
                IllegalStateException.class,
                () -> SecurityStartupValidator.validate(Set.of("prod"), "  ", STRONG_DB_PASSWORD));
    }

    @Test
    void failsOutsideDevWhenJwtSecretIsKnownDevelopmentDefault() {
        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> SecurityStartupValidator.validate(Set.of(), KNOWN_DEV_SECRET, STRONG_DB_PASSWORD));
        assertTrue(ex.getMessage().contains("known development default"));
        assertFalse(ex.getMessage().contains(KNOWN_DEV_SECRET), "message must never print the value");
    }

    @Test
    void failsOutsideDevWhenJwtSecretIsTooShort() {
        assertThrows(
                IllegalStateException.class,
                () -> SecurityStartupValidator.validate(Set.of(), "short-secret", STRONG_DB_PASSWORD));
    }

    @Test
    void failsOutsideDevWhenDbPasswordIsAbsentOrKnownDefault() {
        assertThrows(
                IllegalStateException.class,
                () -> SecurityStartupValidator.validate(Set.of(), STRONG_SECRET, null));
        assertThrows(
                IllegalStateException.class,
                () -> SecurityStartupValidator.validate(Set.of(), STRONG_SECRET, "flowdesk"));
    }

    @Test
    void passesInDevDemoAndTestEvenWithDevelopmentDefaults() {
        for (String profile : Set.of("dev", "demo", "test")) {
            assertDoesNotThrow(
                    () -> SecurityStartupValidator.validate(Set.of(profile), KNOWN_DEV_SECRET, "flowdesk"),
                    profile);
            assertDoesNotThrow(() -> SecurityStartupValidator.validate(Set.of(profile), null, null), profile);
        }
    }

    @Test
    void passesOutsideDevWithStrongSecrets() {
        assertDoesNotThrow(
                () -> SecurityStartupValidator.validate(Set.of(), STRONG_SECRET, STRONG_DB_PASSWORD));
        assertDoesNotThrow(
                () -> SecurityStartupValidator.validate(Set.of("prod"), STRONG_SECRET, STRONG_DB_PASSWORD));
    }
}
