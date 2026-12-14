package com.neuroforge.nexus.cicd;

import com.fasterxml.jackson.databind.JsonNode;
import com.neuroforge.nexus.api.dto.ProjectResponse;
import com.neuroforge.nexus.project.ProjectService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SonarCloudQualityService {
    private static final String METRICS =
            "bugs,vulnerabilities,code_smells,coverage,duplicated_lines_density,ncloc";
    private static final Pattern GITHUB_REPOSITORY =
            Pattern.compile("(?i)(?:github\\.com[:/])([^/]+)/([^/]+?)(?:\\.git)?/?$");

    private final ProjectService projects;
    private final String token;
    private final RestClient sonarClient;

    public SonarCloudQualityService(
            ProjectService projects,
            @Value("${SONAR_TOKEN:}") String token
    ) {
        this.projects = projects;
        this.token = token == null ? "" : token.trim();
        this.sonarClient = RestClient.builder()
                .baseUrl("https://sonarcloud.io/api")
                .build();
    }

    public List<SonarQualityProjectResponse> visibleProjectMetrics() {
        return projects.visibleProjects().stream()
                .map(this::loadProjectMetrics)
                .toList();
    }

    private SonarQualityProjectResponse loadProjectMetrics(ProjectResponse project) {
        String projectKey = deriveProjectKey(project.repositoryUrl());
        if (token.isBlank()) {
            return unavailable(project, projectKey, false,
                    "SonarCloud is not connected to this NeuroForge backend yet. Configure the SONAR_TOKEN environment variable on the backend.");
        }
        if (projectKey == null) {
            return unavailable(project, null, true,
                    "Add a GitHub repository URL to this project to identify its SonarCloud project.");
        }

        try {
            JsonNode response = sonarClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/measures/component")
                            .queryParam("component", projectKey)
                            .queryParam("metricKeys", METRICS)
                            .build())
                    .headers(headers -> headers.setBasicAuth(token, ""))
                    .retrieve()
                    .body(JsonNode.class);

            JsonNode component = response == null ? null : response.path("component");
            if (component == null || component.isMissingNode() || component.isNull()) {
                return unavailable(project, projectKey, true,
                        "SonarCloud did not return this project. Check that the project key matches the repository's SonarCloud project.");
            }

            JsonNode gateResponse = sonarClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/qualitygates/project_status")
                            .queryParam("projectKey", projectKey)
                            .build())
                    .headers(headers -> headers.setBasicAuth(token, ""))
                    .retrieve()
                    .body(JsonNode.class);
            String qualityGate = gateResponse == null ? null
                    : gateResponse.path("projectStatus").path("status").asText(null);

            JsonNode analysisResponse = sonarClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/project_analyses/search")
                            .queryParam("project", projectKey)
                            .queryParam("ps", 1)
                            .build())
                    .headers(headers -> headers.setBasicAuth(token, ""))
                    .retrieve()
                    .body(JsonNode.class);
            JsonNode analyses = analysisResponse == null ? null : analysisResponse.path("analyses");
            String lastAnalysisDate = analyses != null && analyses.isArray() && !analyses.isEmpty()
                    ? analyses.get(0).path("date").asText(null) : null;

            return new SonarQualityProjectResponse(
                    project.id(), project.name(), project.repositoryUrl(), projectKey,
                    true, true, null,
                    qualityGate,
                    longMetric(component, "bugs"),
                    longMetric(component, "vulnerabilities"),
                    longMetric(component, "code_smells"),
                    doubleMetric(component, "coverage"),
                    doubleMetric(component, "duplicated_lines_density"),
                    longMetric(component, "ncloc"),
                    lastAnalysisDate
            );
        } catch (RestClientException exception) {
            return unavailable(project, projectKey, true,
                    "SonarCloud metrics could not be loaded. Confirm the SONAR_TOKEN permissions and the project's SonarCloud key.");
        }
    }

    private SonarQualityProjectResponse unavailable(
            ProjectResponse project, String projectKey, boolean connected, String message
    ) {
        return new SonarQualityProjectResponse(
                project.id(), project.name(), project.repositoryUrl(), projectKey,
                connected, false, message, null, null, null, null, null, null, null, null
        );
    }

    private static String deriveProjectKey(String repositoryUrl) {
        if (repositoryUrl == null || repositoryUrl.isBlank()) return null;
        Matcher matcher = GITHUB_REPOSITORY.matcher(repositoryUrl.trim());
        if (!matcher.find()) return null;
        return matcher.group(1) + "_" + matcher.group(2);
    }

    private static JsonNode metric(JsonNode component, String key) {
        JsonNode measures = component.path("measures");
        if (!measures.isArray()) return null;
        for (JsonNode measure : measures) {
            if (key.equals(measure.path("metric").asText())) return measure.get("value");
        }
        return null;
    }

    private static String textMetric(JsonNode component, String key) {
        JsonNode value = metric(component, key);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static Long longMetric(JsonNode component, String key) {
        JsonNode value = metric(component, key);
        if (value == null || value.isNull() || value.asText().isBlank()) return null;
        try { return Math.round(Double.parseDouble(value.asText())); }
        catch (NumberFormatException ignored) { return null; }
    }

    private static Double doubleMetric(JsonNode component, String key) {
        JsonNode value = metric(component, key);
        if (value == null || value.isNull() || value.asText().isBlank()) return null;
        try { return Double.parseDouble(value.asText()); }
        catch (NumberFormatException ignored) { return null; }
    }

    public record SonarQualityProjectResponse(
            UUID projectId,
            String projectName,
            String repositoryUrl,
            String projectKey,
            boolean connected,
            boolean available,
            String message,
            String qualityGate,
            Long bugs,
            Long vulnerabilities,
            Long codeSmells,
            Double coverage,
            Double duplicatedLinesDensity,
            Long linesOfCode,
            String lastAnalysisDate
    ) { }
}
