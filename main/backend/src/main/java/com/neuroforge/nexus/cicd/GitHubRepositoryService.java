package com.neuroforge.nexus.cicd;

import com.fasterxml.jackson.databind.JsonNode;
import com.goterl.lazysodium.LazySodiumJava;
import com.goterl.lazysodium.SodiumJava;
import com.goterl.lazysodium.utils.Key;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class GitHubRepositoryService {

    private static final Pattern OWNER_OR_REPO =
            Pattern.compile("[A-Za-z0-9_.-]+");
    private static final String WORKFLOW_PATH =
            ".github/workflows/neuroforge-ci.yml";
    private static final String SECRET_NAME = "NEUROFORGE_CICD_SECRET";
    private static final String WORKFLOW_MARKER =
            "# Managed by NeuroForge Nexus. Changes may be replaced during reprovisioning.";

    private static final String WORKFLOW_CONTENT = """
            # Managed by NeuroForge Nexus. Changes may be replaced during reprovisioning.
            name: NeuroForge Project CI

            on:
              push:
              pull_request:
              workflow_dispatch:

            permissions:
              contents: read

            jobs:
              build-and-report:
                runs-on: ubuntu-latest
                timeout-minutes: 30
                steps:
                  - name: Report build started
                    id: report_start
                    env:
                      CICD_SECRET: ${{ secrets.NEUROFORGE_CICD_SECRET }}
                      WORKFLOW_NAME: ${{ github.workflow }}
                      REPOSITORY: ${{ github.repository }}
                      BRANCH: ${{ github.head_ref || github.ref_name }}
                      COMMIT_SHA: ${{ github.sha }}
                      RUN_ID: ${{ github.run_id }}
                      RUN_ATTEMPT: ${{ github.run_attempt }}
                      TRIGGER_EVENT: ${{ github.event_name }}
                      RUN_URL: ${{ github.server_url }}/${{ github.repository }}/actions/runs/${{ github.run_id }}
                    run: |
                      STARTED_AT="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
                      jq -n \\
                        --arg workflowName "$WORKFLOW_NAME" \\
                        --arg repository "$REPOSITORY" \\
                        --arg branch "$BRANCH" \\
                        --arg commitSha "$COMMIT_SHA" \\
                        --argjson runId "$RUN_ID" \\
                        --argjson runAttempt "$RUN_ATTEMPT" \\
                        --arg triggerEvent "$TRIGGER_EVENT" \\
                        --arg runUrl "$RUN_URL" \\
                        --arg startedAt "$STARTED_AT" \\
                        '{workflowName:$workflowName,repository:$repository,branch:$branch,commitSha:$commitSha,runId:$runId,runAttempt:$runAttempt,triggerEvent:$triggerEvent,runUrl:$runUrl,startedAt:$startedAt}' > start.json
                      curl --fail-with-body --silent --show-error \\
                        --connect-timeout 10 --max-time 30 \\
                        -X POST "https://neuro-forge-nexus.onrender.com/api/cicd/builds/start" \\
                        -H "Content-Type: application/json" \\
                        -H "X-CICD-SECRET: $CICD_SECRET" \\
                        --data-binary @start.json

                  - name: Checkout source
                    uses: actions/checkout@v4

                  - name: Detect supported project roots
                    id: detect
                    shell: bash
                    run: |
                      set -euo pipefail
                      find_roots() {
                        local filename="$1"
                        local candidate
                        local parent
                        local covered
                        local -a candidates=()
                        local -a selected=()
                        mapfile -t candidates < <(
                          find . -maxdepth 8 -type f -name "$filename" \\
                            -not -path './.git/*' -not -path '*/node_modules/*' \\
                            -not -path '*/target/*' -printf '%h\\n' | sort -u
                        )
                        for candidate in "${candidates[@]}"; do
                          covered=false
                          for parent in "${selected[@]}"; do
                            if [[ "$candidate" == "$parent/"* ]]; then
                              covered=true
                              break
                            fi
                          done
                          if [ "$covered" = false ]; then
                            selected+=("$candidate")
                          fi
                        done
                        printf '%s\\n' "${selected[@]}"
                      }
                      JAVA_DIRS="$(find_roots pom.xml)"
                      NODE_DIRS="$(find_roots package.json)"
                      STATIC_DIRS="$(find_roots index.html)"
                      {
                        echo "java_dirs<<EOF"
                        printf '%s\\n' "$JAVA_DIRS"
                        echo "EOF"
                        echo "node_dirs<<EOF"
                        printf '%s\\n' "$NODE_DIRS"
                        echo "EOF"
                        echo "static_dirs<<EOF"
                        printf '%s\\n' "$STATIC_DIRS"
                        echo "EOF"
                      } >> "$GITHUB_OUTPUT"
                      if [ -z "$JAVA_DIRS" ] && [ -z "$NODE_DIRS" ] && [ -z "$STATIC_DIRS" ]; then
                        echo "No supported Maven, Node, or static website project root was found."
                        exit 1
                      fi

                  - name: Set up Java 21
                    if: steps.detect.outputs.java_dirs != ''
                    uses: actions/setup-java@v4
                    with:
                      distribution: temurin
                      java-version: '21'

                  - name: Set up Node.js
                    if: steps.detect.outputs.node_dirs != ''
                    uses: actions/setup-node@v4
                    with:
                      node-version: '22'

                  - name: Build and test Maven projects
                    if: steps.detect.outputs.java_dirs != ''
                    env:
                      JAVA_DIRS: ${{ steps.detect.outputs.java_dirs }}
                    shell: bash
                    run: |
                      set -euo pipefail
                      while IFS= read -r project_dir; do
                        [ -z "$project_dir" ] && continue
                        echo "Building Maven project in $project_dir"
                        (cd "$project_dir" && mvn --batch-mode --no-transfer-progress verify)
                      done <<< "$JAVA_DIRS"

                  - name: Build and test Node projects
                    if: steps.detect.outputs.node_dirs != ''
                    env:
                      NODE_DIRS: ${{ steps.detect.outputs.node_dirs }}
                      CI: 'true'
                    shell: bash
                    run: |
                      set -euo pipefail
                      while IFS= read -r project_dir; do
                        [ -z "$project_dir" ] && continue
                        echo "Building Node project in $project_dir"
                        (
                          cd "$project_dir"
                          if [ ! -f package-lock.json ] && [ ! -f npm-shrinkwrap.json ]; then
                            echo "ERROR: Node.js projects must commit package-lock.json or npm-shrinkwrap.json."
                            exit 1
                          fi

                          npm ci --ignore-scripts
                          npm run build --if-present
                          npm test --if-present
                        )
                      done <<< "$NODE_DIRS"

                  - name: Validate static websites
                    if: steps.detect.outputs.static_dirs != ''
                    env:
                      STATIC_DIRS: ${{ steps.detect.outputs.static_dirs }}
                    shell: bash
                    run: |
                      set -euo pipefail
                      while IFS= read -r project_dir; do
                        [ -z "$project_dir" ] && continue
                        echo "Validating static website in $project_dir"
                        (
                          cd "$project_dir"
                          test -s index.html
                          if [ -f style.css ]; then test -s style.css; fi
                          if [ -f script.js ]; then
                            test -s script.js
                            node --check script.js
                          fi
                        )
                      done <<< "$STATIC_DIRS"

                  - name: SonarQube Cloud code quality analysis
                    if: ${{ vars.SONAR_ENABLED == 'true' }}
                    uses: SonarSource/sonarqube-scan-action@fd88b7d7ccbaefd23d8f36f73b59db7a3d246602 # v6.0.0
                    env:
                      SONAR_HOST_URL: ${{ secrets.SONAR_HOST_URL }}
                      SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}
                    with:
                      args: >
                        -Dsonar.organization=${{ vars.SONAR_ORGANIZATION }}
                        -Dsonar.projectKey=${{ vars.SONAR_PROJECT_KEY }}
                        -Dsonar.projectName=${{ github.repository }}
                        -Dsonar.sources=.
                        -Dsonar.exclusions=**/.git/**,**/node_modules/**,**/target/**,**/dist/**
                        -Dsonar.qualitygate.wait=true

                  - name: Build Docker image when a Dockerfile exists
                    id: docker_build
                    if: always()
                    shell: bash
                    run: |
                      set -euo pipefail
                      DOCKERFILE="$(find . -maxdepth 8 -type f -name Dockerfile -not -path './.git/*' -not -path '*/node_modules/*' | sort | head -n 1)"
                      if [ -z "$DOCKERFILE" ]; then
                        echo "stage_status=SKIPPED" >> "$GITHUB_OUTPUT"
                        echo "No Dockerfile found; Docker build stage skipped."
                        exit 0
                      fi
                      CONTEXT="$(dirname "$DOCKERFILE")"
                      docker build --pull -t "neuroforge-ci:$GITHUB_SHA" -f "$DOCKERFILE" "$CONTEXT"
                      echo "stage_status=SUCCESS" >> "$GITHUB_OUTPUT"

                  - name: Report Docker stage to NeuroForge Nexus
                    if: always() && steps.report_start.outcome == 'success'
                    env:
                      CICD_SECRET: ${{ secrets.NEUROFORGE_CICD_SECRET }}
                      REPOSITORY: ${{ github.repository }}
                      RUN_ID: ${{ github.run_id }}
                      COMMIT_SHA: ${{ github.sha }}
                      DOCKER_OUTCOME: ${{ steps.docker_build.outcome }}
                      DOCKER_STATUS: ${{ steps.docker_build.outputs.stage_status }}
                    run: |
                      STAGE_STATUS="$DOCKER_STATUS"
                      if [ "$DOCKER_OUTCOME" = "failure" ]; then STAGE_STATUS="FAILURE"; fi
                      if [ -z "$STAGE_STATUS" ]; then STAGE_STATUS="SKIPPED"; fi
                      COMPLETED_AT="$(date -u +'%Y-%m-%dT%H:%M:%SZ')"
                      jq -n --arg repository "$REPOSITORY" --argjson runId "$RUN_ID" --arg commitSha "$COMMIT_SHA" --arg stageName "Docker" --arg status "$STAGE_STATUS" --arg completedAt "$COMPLETED_AT" '{repository:$repository,runId:$runId,commitSha:$commitSha,stageName:$stageName,status:$status,message:"Docker image build stage",completedAt:$completedAt}' > stage.json
                      curl --fail-with-body --silent --show-error --connect-timeout 10 --max-time 30 -X POST "https://neuro-forge-nexus.onrender.com/api/cicd/delivery/stages" -H "Content-Type: application/json" -H "X-CICD-SECRET: $CICD_SECRET" --data-binary @stage.json

                  - name: Report build completion
                    if: always() && steps.report_start.outcome == 'success'
                    env:
                      CICD_SECRET: ${{ secrets.NEUROFORGE_CICD_SECRET }}
                      REPOSITORY: ${{ github.repository }}
                      RUN_ID: ${{ github.run_id }}
                      RUN_ATTEMPT: ${{ github.run_attempt }}
                      JOB_STATUS: ${{ job.status }}
                    run: |
                      if [ "$JOB_STATUS" = "cancelled" ]; then
                        BUILD_STATUS="CANCELLED"
                      elif [ "$JOB_STATUS" = "success" ]; then
                        BUILD_STATUS="SUCCESS"
                      else
                        BUILD_STATUS="FAILURE"
                      fi
                      COMPLETED_AT="$(date -u +'%Y-%m-%dT%H:%M:%SZ')"
                      ERROR_SUMMARY=""
                      if [ "$BUILD_STATUS" = "FAILURE" ]; then
                        ERROR_SUMMARY="The project's build, tests, or supported-layout validation failed. Inspect the GitHub Actions run for details."
                      fi
                      jq -n \\
                        --arg repository "$REPOSITORY" \\
                        --argjson runId "$RUN_ID" \\
                        --argjson runAttempt "$RUN_ATTEMPT" \\
                        --arg status "$BUILD_STATUS" \\
                        --arg completedAt "$COMPLETED_AT" \\
                        --arg errorSummary "$ERROR_SUMMARY" \\
                        '{repository:$repository,runId:$runId,runAttempt:$runAttempt,status:$status,completedAt:$completedAt,errorSummary:$errorSummary}' > complete.json
                      curl --fail-with-body --silent --show-error \\
                        --connect-timeout 10 --max-time 30 \\
                        -X POST "https://neuro-forge-nexus.onrender.com/api/cicd/builds/complete" \\
                        -H "Content-Type: application/json" \\
                        -H "X-CICD-SECRET: $CICD_SECRET" \\
                        --data-binary @complete.json
            """;

    private final GitHubAppTokenService tokenService;
    private final RestClient restClient;
    private final RepositoryWebhookSecretService webhookSecrets;

    public GitHubRepositoryService(
            GitHubAppTokenService tokenService,
            RepositoryWebhookSecretService webhookSecrets
    ) {
        this.tokenService = tokenService;
        this.webhookSecrets = webhookSecrets;
        this.restClient = RestClient.builder()
                .baseUrl("https://api.github.com")
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
    }

    public RepositoryInfo verifyRepository(String repositoryUrl) {
        String[] parts = parseRepositoryUrl(repositoryUrl);
        String token = tokenService.createInstallationToken();

        try {
            JsonNode response = restClient.get()
                    .uri("/repos/{owner}/{repository}", parts[0], parts[1])
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null || response.get("full_name") == null) {
                throw new IllegalStateException(
                        "GitHub returned an invalid repository response."
                );
            }

            return repositoryInfo(response);
        } catch (RestClientResponseException exception) {
            throw translateGitHubException(exception, "repository verification");
        }
    }

    /**
     * Installs or updates the Nexus-managed workflow and configures the
     * repository Actions secret. Existing non-Nexus workflows are never overwritten.
     */
    public ProvisioningResult provisionCi(String repositoryUrl) {
        String[] parts = parseRepositoryUrl(repositoryUrl);
        String owner = parts[0];
        String repository = parts[1];
        String token = tokenService.createInstallationToken();

        try {
            JsonNode repoResponse = restClient.get()
                    .uri("/repos/{owner}/{repository}", owner, repository)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(JsonNode.class);

            if (repoResponse == null || repoResponse.get("full_name") == null) {
                throw new IllegalStateException(
                        "GitHub returned an invalid repository response."
                );
            }

            RepositoryInfo repositoryInfo = repositoryInfo(repoResponse);
            String repositorySecret =
                    webhookSecrets.secretForRepository(repositoryInfo.fullName());
            configureActionsSecret(owner, repository, token, repositorySecret);
            WorkflowWriteResult workflowResult =
                    installManagedWorkflow(owner, repository, token);

            return new ProvisioningResult(
                    repositoryInfo.fullName(),
                    repositoryInfo.defaultBranch(),
                    WORKFLOW_PATH,
                    SECRET_NAME,
                    workflowResult.action(),
                    "GitHub Actions CI has been configured for this repository."
            );
        } catch (RestClientResponseException exception) {
            throw translateGitHubException(exception, "CI provisioning");
        }
    }

    private void configureActionsSecret(
            String owner,
            String repository,
            String token,
            String repositorySecret
    ) {
        JsonNode publicKey = restClient.get()
                .uri("/repos/{owner}/{repository}/actions/secrets/public-key",
                        owner, repository)
                .header("Authorization", "Bearer " + token)
                .retrieve()
                .body(JsonNode.class);

        if (publicKey == null
                || publicKey.get("key") == null
                || publicKey.get("key_id") == null) {
            throw new IllegalStateException(
                    "GitHub did not return the repository Actions public key."
            );
        }

        try {
            LazySodiumJava sodium = new LazySodiumJava(
                    new SodiumJava(), StandardCharsets.UTF_8
            );
            String encryptedHex = sodium.cryptoBoxSealEasy(
                    repositorySecret,
                    Key.fromBase64String(publicKey.get("key").asText())
            );
            String encryptedValue = Base64.getEncoder().encodeToString(
                    HexFormat.of().parseHex(encryptedHex)
            );

            restClient.put()
                    .uri("/repos/{owner}/{repository}/actions/secrets/{secretName}",
                            owner, repository, SECRET_NAME)
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "encrypted_value", encryptedValue,
                            "key_id", publicKey.get("key_id").asText()
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException exception) {
            throw translateGitHubException(exception, "Actions secret configuration");
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Unable to encrypt the CI/CD secret for GitHub Actions.",
                    exception
            );
        }
    }

    private WorkflowWriteResult installManagedWorkflow(
            String owner,
            String repository,
            String token
    ) {
        JsonNode existingFile = null;
        try {
            existingFile = restClient.get()
                    .uri("/repos/{owner}/{repository}/contents/.github/workflows/neuroforge-ci.yml",
                            owner, repository)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode() != HttpStatus.NOT_FOUND) {
                throw translateGitHubException(exception, "workflow inspection");
            }
        }

        Map<String, Object> requestBody;
        String action;
        if (existingFile == null) {
            requestBody = Map.of(
                    "message", "Configure NeuroForge Nexus CI workflow",
                    "content", Base64.getEncoder().encodeToString(
                            WORKFLOW_CONTENT.getBytes(StandardCharsets.UTF_8)
                    )
            );
            action = "created";
        } else {
            String existingContent = decodeGitHubFile(existingFile);
            if (!existingContent.contains(WORKFLOW_MARKER)) {
                throw new IllegalStateException(
                        "A workflow already exists at " + WORKFLOW_PATH
                        + " and is not managed by NeuroForge Nexus. "
                        + "It was left unchanged."
                );
            }
            if (existingFile.get("sha") == null) {
                throw new IllegalStateException(
                        "GitHub did not return the existing workflow file SHA."
                );
            }
            requestBody = Map.of(
                    "message", "Update NeuroForge Nexus CI workflow",
                    "content", Base64.getEncoder().encodeToString(
                            WORKFLOW_CONTENT.getBytes(StandardCharsets.UTF_8)
                    ),
                    "sha", existingFile.get("sha").asText()
            );
            action = "updated";
        }

        restClient.put()
                .uri("/repos/{owner}/{repository}/contents/.github/workflows/neuroforge-ci.yml",
                        owner, repository)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .toBodilessEntity();

        return new WorkflowWriteResult(action);
    }

    private String decodeGitHubFile(JsonNode file) {
        if (file.get("content") == null
                || !"base64".equalsIgnoreCase(file.path("encoding").asText())) {
            throw new IllegalStateException(
                    "GitHub returned an unsupported workflow file encoding."
            );
        }
        return new String(
                Base64.getMimeDecoder().decode(file.get("content").asText()),
                StandardCharsets.UTF_8
        );
    }

    private RepositoryInfo repositoryInfo(JsonNode response) {
        String defaultBranch = response.hasNonNull("default_branch")
                ? response.get("default_branch").asText()
                : "main";
        return new RepositoryInfo(
                response.get("full_name").asText(),
                defaultBranch,
                response.path("private").asBoolean()
        );
    }

    private RuntimeException translateGitHubException(
            RestClientResponseException exception,
            String operation
    ) {
        // GitHub's response body contains the actionable API error (for example,
        // "Resource not accessible by integration"). Keep it in server logs so
        // provisioning failures can be diagnosed without exposing credentials.
        String responseBody = exception.getResponseBodyAsString();
        if (responseBody == null || responseBody.isBlank()) {
            responseBody = exception.getStatusText();
        }
        responseBody = responseBody == null ? "" : responseBody
                .replaceAll("[\\r\\n\\t]+", " ")
                .trim();
        if (responseBody.length() > 1000) {
            responseBody = responseBody.substring(0, 1000);
        }

        String message = "GitHub " + operation + " failed with HTTP "
                + exception.getStatusCode().value()
                + (responseBody.isBlank() ? "." : ": " + responseBody);

        if (exception.getStatusCode() == HttpStatus.NOT_FOUND
                || exception.getStatusCode() == HttpStatus.FORBIDDEN) {
            return new IllegalArgumentException(message);
        }
        return new IllegalStateException(message, exception);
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
                throw new IllegalArgumentException("Invalid GitHub repository URL.");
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
            throw new IllegalArgumentException("Invalid GitHub repository URL.");
        }
    }

    public record RepositoryInfo(
            String fullName,
            String defaultBranch,
            boolean isPrivate
    ) { }

    public record ProvisioningResult(
            String repository,
            String defaultBranch,
            String workflowPath,
            String secretName,
            String workflowAction,
            String message
    ) { }

    private record WorkflowWriteResult(String action) { }
}