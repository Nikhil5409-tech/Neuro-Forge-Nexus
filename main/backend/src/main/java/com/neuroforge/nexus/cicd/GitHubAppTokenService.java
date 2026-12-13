
package com.neuroforge.nexus.cicd;

import com.fasterxml.jackson.databind.JsonNode;
import io.jsonwebtoken.Jwts;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.openssl.PEMKeyPair;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.StringReader;
import java.security.PrivateKey;
import java.security.Security;
import java.time.Instant;
import java.util.Date;

@Service
public class GitHubAppTokenService {

    private final String appId;
    private final String installationId;
    private final String privateKey;

    private final RestClient restClient;

    public GitHubAppTokenService(
            @Value("${app.github.app-id:}") String appId,
            @Value("${app.github.installation-id:}") String installationId,
            @Value("${app.github.private-key:}") String privateKey
    ) {
        this.appId = appId;
        this.installationId = installationId;
        this.privateKey = privateKey;

        this.restClient = RestClient.builder()
                .baseUrl("https://api.github.com")
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
    }

    public String createInstallationToken() {
        validateConfiguration();

        try {
            String jwt = createAppJwt();

            JsonNode response = restClient.post()
                    .uri("/app/installations/{installationId}/access_tokens",
                            installationId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + jwt)
                    .body("{}")
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null || response.get("token") == null) {
                throw new IllegalStateException(
                        "GitHub did not return an installation token."
                );
            }

            return response.get("token").asText();

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to obtain GitHub installation token. "
                    + "Check GitHub App configuration and repository installation.",
                    exception
            );
        }
    }

    private String createAppJwt() throws Exception {
        PrivateKey key = loadPrivateKey();

        Instant now = Instant.now();

        return Jwts.builder()
                .issuer(appId)
                .issuedAt(Date.from(now.minusSeconds(30)))
                .expiration(Date.from(now.plusSeconds(540)))
                .signWith(key, Jwts.SIG.RS256)
                .compact();
    }

    private PrivateKey loadPrivateKey() throws Exception {
        Security.addProvider(new BouncyCastleProvider());

        String normalizedKey = privateKey
                .replace("\\n", "\n")
                .trim();

        try (PEMParser parser =
                     new PEMParser(new StringReader(normalizedKey))) {

            Object pemObject = parser.readObject();

            if (pemObject == null) {
                throw new IllegalArgumentException(
                        "GitHub private key is empty or invalid."
                );
            }

            JcaPEMKeyConverter converter =
                    new JcaPEMKeyConverter().setProvider("BC");

            if (pemObject instanceof PEMKeyPair keyPair) {
                return converter.getKeyPair(keyPair).getPrivate();
            }

            if (pemObject instanceof PrivateKeyInfo privateKeyInfo) {
                return converter.getPrivateKey(privateKeyInfo);
            }

            throw new IllegalArgumentException(
                    "Unsupported GitHub private key format."
            );
        }
    }

    private void validateConfiguration() {
        if (appId == null || appId.isBlank()
                || installationId == null || installationId.isBlank()
                || privateKey == null || privateKey.isBlank()) {
            throw new IllegalStateException(
                    "GitHub App configuration is missing. "
                    + "Check GITHUB_APP_ID, GITHUB_INSTALLATION_ID "
                    + "and GITHUB_PRIVATE_KEY."
            );
        }
    }
}
