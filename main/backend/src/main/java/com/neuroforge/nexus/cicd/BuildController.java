
package com.neuroforge.nexus.cicd;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cicd/builds")
public class BuildController {

    private final BuildService buildService;
    private final String webhookSecret;

    public BuildController(
            BuildService buildService,
            @Value("${app.cicd.webhook-secret:}") String webhookSecret
    ) {
        this.buildService = buildService;
        this.webhookSecret = webhookSecret;
    }

    private boolean isValidSecret(String providedSecret) {
        if (webhookSecret == null || webhookSecret.isBlank()
                || providedSecret == null) {
            return false;
        }

        return MessageDigest.isEqual(
                webhookSecret.getBytes(StandardCharsets.UTF_8),
                providedSecret.getBytes(StandardCharsets.UTF_8)
        );
    }

    @PostMapping("/start")
    public ResponseEntity<?> startBuild(
            @RequestHeader(value = "X-CICD-SECRET", required = false)
            String providedSecret,
            @RequestBody StartBuildRequest request
    ) {
        if (!isValidSecret(providedSecret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Invalid CI/CD integration secret"));
        }

        Build build = buildService.startBuild(
                request.workflowName(),
                request.repository(),
                request.branch(),
                request.commitSha(),
                request.runId(),
                request.runAttempt(),
                request.triggerEvent(),
                request.runUrl(),
                request.startedAt()
        );

        return ResponseEntity.ok(build);
    }

    @PostMapping("/complete")
    public ResponseEntity<?> completeBuild(
            @RequestHeader(value = "X-CICD-SECRET", required = false)
            String providedSecret,
            @RequestBody CompleteBuildRequest request
    ) {
        if (!isValidSecret(providedSecret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Invalid CI/CD integration secret"));
        }

        Build build = buildService.completeBuild(
                request.repository(),
                request.runId(),
                request.runAttempt(),
                request.status(),
                request.completedAt(),
                request.errorSummary()
        );

        return ResponseEntity.ok(build);
    }

    @GetMapping
    public List<Build> getAllBuilds() {
        return buildService.getAllBuilds();
    }

    @GetMapping("/status/{status}")
    public List<Build> getBuildsByStatus(
            @PathVariable Build.Status status
    ) {
        return buildService.getBuildsByStatus(status);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(
            IllegalArgumentException exception
    ) {
        return ResponseEntity.badRequest().body(
                Map.of("message", safeMessage(exception))
        );
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(
            EntityNotFoundException exception
    ) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                Map.of("message", safeMessage(exception))
        );
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleConflict(
            IllegalStateException exception
    ) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                Map.of("message", safeMessage(exception))
        );
    }

    private String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank()
                ? "Request could not be processed"
                : message;
    }

    public record StartBuildRequest(
            String workflowName,
            String repository,
            String branch,
            String commitSha,
            Long runId,
            Integer runAttempt,
            String triggerEvent,
            String runUrl,
            Instant startedAt
    ) {
    }

    public record CompleteBuildRequest(
            String repository,
            Long runId,
            Integer runAttempt,
            Build.Status status,
            Instant completedAt,
            String errorSummary
    ) {
    }
}
