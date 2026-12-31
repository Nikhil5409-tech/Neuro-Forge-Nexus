package com.neuroforge.nexus.monitoring;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/monitoring")
public class MonitoringController {
    private final RestClient client;
    private final String queryUrl;
    private final boolean configured;

    public MonitoringController(
            RestClient.Builder builder,
            @Value("${app.monitoring.prometheus-query-url:}") String queryUrl,
            @Value("${app.monitoring.prometheus-username:}") String username,
            @Value("${app.monitoring.prometheus-read-token:}") String token
    ) {
        this.queryUrl = queryUrl == null ? "" : queryUrl.trim();
        this.configured = !this.queryUrl.isBlank() && username != null && !username.isBlank()
                && token != null && !token.isBlank();
        this.client = configured ? builder.clone().defaultHeaders(headers ->
                headers.setBasicAuth(username, token)).build() : builder.build();
    }

    @GetMapping("/overview")
    public Map<String, Object> overview() {
        if (!configured) return Map.of("configured", false, "message",
                "Grafana Cloud Prometheus read credentials are not configured.");
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("backendUp", query("up{job=\"neuroforge-render-backend\"}"));
        metrics.put("jvmHeapUsedBytes", query("sum(jvm_memory_used_bytes{area=\"heap\"})"));
        metrics.put("jvmHeapMaxBytes", query("sum(jvm_memory_max_bytes{area=\"heap\"})"));
        metrics.put("processCpuUsage", query("process_cpu_usage"));
        metrics.put("httpRequestRate", query("sum(rate(http_server_requests_seconds_count[5m]))"));
        metrics.put("http5xxRate", query("sum(rate(http_server_requests_seconds_count{status=~\"5..\"}[5m]))"));
        metrics.put("httpAverageLatencySeconds", query("sum(rate(http_server_requests_seconds_sum[5m])) / clamp_min(sum(rate(http_server_requests_seconds_count[5m])), 1)"));
        return Map.of("configured", true, "metrics", metrics);
    }

    @GetMapping("/alerts")
    public Map<String, Object> alerts() {
        if (!configured) return Map.of("configured", false, "alerts", List.of());
        Object firing = query("count(ALERTS{alertstate=\"firing\"})");
        Object pending = query("count(ALERTS{alertstate=\"pending\"})");
        return Map.of("configured", true, "firingCount", firing == null ? 0 : firing, "pendingCount", pending == null ? 0 : pending);
    }

    private Object query(String promql) {
        try {
            String url = UriComponentsBuilder.fromUriString(queryUrl.replaceAll("/+$", ""))
                    .path("/api/v1/query").queryParam("query", promql).build().toUriString();
            Map<?, ?> response = client.get().uri(url).retrieve().body(Map.class);
            if (response == null || !"success".equals(response.get("status"))) return null;
            Object data = response.get("data");
            if (!(data instanceof Map<?, ?> dataMap)) return null;
            Object results = dataMap.get("result");
            if (!(results instanceof List<?> rows) || rows.isEmpty()) return null;
            Object first = rows.get(0);
            if (!(first instanceof Map<?, ?> row)) return null;
            Object value = row.get("value");
            if (value instanceof List<?> pair && pair.size() > 1) return pair.get(1);
            return null;
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Grafana Cloud metrics query failed. Check the monitoring connection settings.");
        }
    }
}
