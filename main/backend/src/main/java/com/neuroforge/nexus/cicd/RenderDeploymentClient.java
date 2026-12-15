package com.neuroforge.nexus.cicd;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Locale;
import java.util.Map;

@Component
public class RenderDeploymentClient {
    private final RestClient client;
    private final ObjectMapper mapper;
    private final String apiKey;
    private final Map<String, String> serviceIds;

    public RenderDeploymentClient(
            RestClient.Builder builder,
            ObjectMapper mapper,
            @Value("${app.render.api-key:}") String apiKey,
            @Value("${app.render.service-ids:}") String serviceIdsJson) {
        this.client = builder.baseUrl("https://api.render.com/v1")
                .defaultHeader("Accept", "application/json")
                .defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .build();
        this.mapper = mapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        try {
            this.serviceIds = mapper.readValue(serviceIdsJson == null || serviceIdsJson.isBlank() ? "{}" : serviceIdsJson,
                    new TypeReference<Map<String, String>>() {});
        } catch (Exception ex) {
            throw new IllegalStateException("RENDER_SERVICE_IDS must be a JSON object mapping repository names to Render service IDs.", ex);
        }
    }

    public String serviceIdFor(String repository) {
        if (apiKey.isBlank()) throw new IllegalStateException("Render is not configured: set RENDER_API_KEY in the backend environment.");
        String key = normalize(repository);
        String serviceId = serviceIds.entrySet().stream()
                .filter(entry -> normalize(entry.getKey()).equals(key))
                .map(Map.Entry::getValue).findFirst().orElse(null);
        if (serviceId == null || serviceId.isBlank())
            throw new IllegalStateException("No Render service is mapped to repository " + repository + ". Configure RENDER_SERVICE_IDS.");
        return serviceId;
    }

    public JsonNode triggerDeploy(String serviceId, String commitSha) {
        return client.post().uri("/services/{serviceId}/deploys", serviceId)
                .header("Authorization", "Bearer " + apiKey)
                .body(Map.of("commitId", commitSha))
                .retrieve().body(JsonNode.class);
    }

    public JsonNode rollback(String serviceId, String deployId) {
        return client.post().uri("/services/{serviceId}/rollback", serviceId)
                .header("Authorization", "Bearer " + apiKey)
                .body(Map.of("deployId", deployId))
                .retrieve().body(JsonNode.class);
    }

    public JsonNode getDeploy(String serviceId, String deployId) {
        return client.get().uri("/services/{serviceId}/deploys/{deployId}", serviceId, deployId)
                .header("Authorization", "Bearer " + apiKey)
                .retrieve().body(JsonNode.class);
    }

    public static String normalize(String value) {
        if (value == null) return "";
        return value.trim()
                .replaceFirst("(?i)^git@github\\.com:", "")
                .replaceFirst("(?i)^https?://(www\\.)?github\\.com/", "")
                .replaceFirst("(?i)\\.git$", "")
                .replaceFirst("/$", "")
                .toLowerCase(Locale.ROOT);
    }
}
