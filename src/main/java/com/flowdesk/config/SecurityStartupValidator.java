package com.flowdesk.config;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Fail-fast guard against insecure deployments.
 *
 * <p>The development defaults for the JWT secret and the database password only exist under the
 * explicit {@code dev}/{@code demo} profiles (see {@code application.yml}). Under any other
 * profile — including no profile at all — startup aborts when a secret is absent, still set to a
 * known development placeholder, or (for the JWT secret) shorter than 32 bytes. Error messages
 * never include the offending value.
 */
@Component
public class SecurityStartupValidator implements BeanFactoryPostProcessor {

    // Runs before regular beans are created, so an insecure deployment aborts
    // before Flyway/JPA or the JWT service get a chance to fail obscurely.

    static final Set<String> EXEMPT_PROFILES = Set.of("dev", "demo", "test");
    static final int MIN_JWT_SECRET_BYTES = 32;

    private final Environment environment;

    public SecurityStartupValidator(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        validate(
                Set.of(environment.getActiveProfiles()),
                environment.getProperty("flowdesk.jwt.secret"),
                environment.getProperty("spring.datasource.password"));
    }

    static void validate(Set<String> activeProfiles, String jwtSecret, String datasourcePassword) {
        if (activeProfiles.stream().anyMatch(EXEMPT_PROFILES::contains)) {
            return;
        }
        if (jwtSecret == null || jwtSecret.isBlank()) {
            throw new IllegalStateException(
                    "JWT_SECRET is required outside the dev/demo/test profiles. "
                            + "Set a long random value (>= 32 bytes) in the environment.");
        }
        if (isKnownDevelopmentDefault(jwtSecret)) {
            throw new IllegalStateException(
                    "JWT_SECRET is still set to a known development default, which is public. "
                            + "Set a long random value (>= 32 bytes) in the environment.");
        }
        if (jwtSecret.getBytes(StandardCharsets.UTF_8).length < MIN_JWT_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET must be at least 32 bytes long outside the dev/demo/test profiles.");
        }
        if (datasourcePassword == null || datasourcePassword.isBlank()) {
            throw new IllegalStateException(
                    "DB_PASSWORD is required outside the dev/demo/test profiles. "
                            + "Set it in the environment.");
        }
        if (isKnownDevelopmentPassword(datasourcePassword)) {
            throw new IllegalStateException(
                    "DB_PASSWORD is still set to a known development default, which is public. "
                            + "Set a real password in the environment.");
        }
    }

    /** Markers of the placeholders shipped for local evaluation; never a real random secret. */
    private static boolean isKnownDevelopmentDefault(String secret) {
        String normalized = secret.toLowerCase(Locale.ROOT);
        return normalized.contains("dev-only")
                || normalized.contains("change-me")
                || normalized.contains("replace");
    }

    private static boolean isKnownDevelopmentPassword(String password) {
        String normalized = password.toLowerCase(Locale.ROOT);
        return normalized.equals("flowdesk") || normalized.startsWith("change");
    }
}
