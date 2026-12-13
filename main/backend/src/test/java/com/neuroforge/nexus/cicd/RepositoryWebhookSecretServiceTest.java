package com.neuroforge.nexus.cicd;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RepositoryWebhookSecretServiceTest {

    private final RepositoryWebhookSecretService secrets =
            new RepositoryWebhookSecretService(
                    "test-only-master-secret-for-unit-tests"
            );

    @Test
    void derivesDifferentSecretsForDifferentRepositories() {
        String first = secrets.secretForRepository("team/alpha");
        String second = secrets.secretForRepository("team/beta");

        assertNotEquals(first, second);
        assertTrue(secrets.isValidSecret("team/alpha", first));
        assertFalse(secrets.isValidSecret("team/beta", first));
    }

    @Test
    void normalizesRepositoryUrlAndGitSuffix() {
        String secret = secrets.secretForRepository("team/alpha");

        assertTrue(secrets.isValidSecret(
                "https://github.com/TEAM/ALPHA.git",
                secret
        ));
    }

    @Test
    void preservesMasterSecretOnlyForNexusOwnRepository() {
        assertTrue(secrets.isValidSecret(
                "Nikhil5409-tech/Neuro-Forge-Nexus",
                "test-only-master-secret-for-unit-tests"
        ));
        assertFalse(secrets.isValidSecret(
                "customer/project",
                "test-only-master-secret-for-unit-tests"
        ));
    }

    @Test
    void rejectsMissingOrInvalidRepositorySecrets() {
        assertFalse(secrets.isValidSecret("team/alpha", null));
        assertFalse(secrets.isValidSecret("team/alpha", "wrong-secret"));
        assertFalse(secrets.isValidSecret("invalid-repository", "wrong-secret"));
    }
}
