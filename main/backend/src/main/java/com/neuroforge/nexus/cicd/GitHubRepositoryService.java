
package com.neuroforge.nexus.cicd;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.util.regex.Pattern;

@Service
public class GitHubRepositoryService {

    private static final Pattern OWNER_OR_REPO =
            Pattern.compile("[A-Za-z0-9_.-]+");

    private final GitHubAppTokenService tokenService;
    private final RestClient restClient;

    public GitHubRepositoryService(GitHubAppTokenService tokenService) {
        this.tokenService = tokenService;
        this.restClient = RestClient.builder()
                .baseUrl("https://api.github.com")
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
    }

    public RepositoryInfo verifyRepository(String repositoryUrl) {
        String[] parts = parseRepositoryUrl(repositoryUrl);

        String owner = parts[0];
        String repository = parts[1];

        String token = tokenService.createInstallationToken();

        try {
            JsonNode response = restClient.get()
                    .uri("/repos/{owner}/{repository}", owner, repository)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null || response.get("full_name") == null) {
                throw new IllegalStateException(
                        "GitHub returned an invalid repository response."
                );
            }

            String fullName = response.get("full_name").asText();

            String defaultBranch = response.hasNonNull("default_branch")
                    ? response.get("default_branch").asText()
                    : "main";

            return new RepositoryInfo(
                    fullName,
                    defaultBranch,
                    response.path("private").asBoolean()
            );

        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode() == HttpStatus.NOT_FOUND
                    || exception.getStatusCode() == HttpStatus.FORBIDDEN) {
                throw new IllegalArgumentException(
                        "The GitHub App cannot access this repository. "
                        + "Check the repository URL and GitHub App installation permissions."
                );
            }

            throw new IllegalStateException(
                    "GitHub repository verification failed with HTTP "
                    + exception.getStatusCode().value() + "."
            );
        }
    }

    private String[] parseRepositoryUrl(String repositoryUrl) {
        if (repositoryUrl == null || repositoryUrl.isBlank()) {
            throw new IllegalArgumentException(
                    "GitHub repository URL is required."
            );
        }

        try {
            URI uri = URI.create(repositoryUrl.trim());

            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || !"github.com".equalsIgnoreCase(uri.getHost())
                    || uri.getUserInfo() != null
                    || uri.getPort() != -1
                    || uri.getQuery() != null
                    || uri.getFragment() != null) {
                throw new IllegalArgumentException(
                        "Only standard HTTPS GitHub repository URLs are supported."
                );
            }

            String path = uri.getPath();

            if (path == null) {
                throw new IllegalArgumentException(
                        "Invalid GitHub repository URL."
                );
            }

            String[] segments = path.replaceAll("^/|/$", "").split("/");

            if (segments.length != 2) {
                throw new IllegalArgumentException(
                        "Enter a repository URL in owner/repository format."
                );
            }

            String owner = segments[0];
            String repository = segments[1].replaceFirst("\\.git$", "");

            if (!OWNER_OR_REPO.matcher(owner).matches()
                    || !OWNER_OR_REPO.matcher(repository).matches()) {
                throw new IllegalArgumentException(
                        "The GitHub repository URL contains invalid characters."
                );
            }

            return new String[]{owner, repository};

        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalArgumentException(
                    "Invalid GitHub repository URL."
            );
        }
    }

    public record RepositoryInfo(
            String fullName,
            String defaultBranch,
            boolean isPrivate
    ) {
    }
}
