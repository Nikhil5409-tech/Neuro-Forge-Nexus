package com.neuroforge.nexus.cicd;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Locale;

@Service
public class RepositoryWebhookSecretService {

    private final String masterSecret;

    public RepositoryWebhookSecretService(
            @Value("${app.cicd.webhook-secret:}") String masterSecret
    ) {
        this.masterSecret = masterSecret;
    }

    /**
     * Derives an independent callback secret for one repository.
     * The master secret never leaves the Nexus backend.
     */
    public String secretForRepository(String repository) {
        if (masterSecret == null || masterSecret.isBlank()) {
            throw new IllegalStateException(
                    "CI/CD webhook master secret is not configured on the backend."
            );
        }

        String normalized = normalizeRepository(repository);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    masterSecret.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            ));
            byte[] digest = mac.doFinal(
                    normalized.getBytes(StandardCharsets.UTF_8)
            );
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to derive the repository CI/CD secret.",
                    exception
            );
        }
    }

    public boolean isValidSecret(String repository, String providedSecret) {
        if (providedSecret == null || providedSecret.isBlank()) {
            return false;
        }
        try {
            String normalizedRepository = normalizeRepository(repository);
            String expectedSecret = normalizedRepository.equals(
                    "nikhil5409-tech/neuro-forge-nexus"
            ) ? masterSecret : secretForRepository(normalizedRepository);
            return MessageDigest.isEqual(
                    expectedSecret.getBytes(StandardCharsets.UTF_8),
                    providedSecret.getBytes(StandardCharsets.UTF_8)
            );
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private String normalizeRepository(String repository) {
        if (repository == null || repository.isBlank()) {
            throw new IllegalArgumentException("Repository is required.");
        }
        String normalized = repository.trim()
                .replaceFirst("(?i)^https?://(www\\.)?github\\.com/", "")
                .replaceFirst("(?i)^git@github\\.com:", "")
                .replaceFirst("(?i)\\.git$", "")
                .replaceAll("/+$", "")
                .toLowerCase(Locale.ROOT);

        if (!normalized.matches("[a-z0-9_.-]+/[a-z0-9_.-]+")) {
            throw new IllegalArgumentException(
                    "Repository must be in owner/repository format."
            );
        }
        return normalized;
    }
}
