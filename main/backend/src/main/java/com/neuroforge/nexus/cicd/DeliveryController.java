package com.neuroforge.nexus.cicd;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/cicd/delivery")
public class DeliveryController {
    private final DeliveryService delivery;
    private final RepositoryWebhookSecretService secrets;
    public DeliveryController(DeliveryService delivery, RepositoryWebhookSecretService secrets) {
        this.delivery=delivery; this.secrets=secrets;
    }

    @GetMapping
    public List<DeliveryRecord> list(@RequestParam(required=false) UUID projectId) {
        return delivery.list(projectId);
    }

    @PostMapping("/stages")
    public ResponseEntity<?> stage(@RequestHeader(value="X-CICD-SECRET", required=false) String secret,
                                   @RequestBody DeliveryService.StageReport report) {
        if (!secrets.isValidSecret(report.repository(), secret))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message","Invalid CI/CD integration secret."));
        return ResponseEntity.ok(delivery.recordStage(report));
    }

    @PostMapping("/deployments")
    public ResponseEntity<?> deployment(@RequestHeader(value="X-CICD-SECRET", required=false) String secret,
                                        @RequestBody DeliveryService.DeploymentReport report) {
        if (!secrets.isValidSecret(report.repository(), secret))
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message","Invalid CI/CD integration secret."));
        return ResponseEntity.ok(delivery.recordDeployment(report));
    }

    @PostMapping("/projects/{projectId}/deploy")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public DeliveryRecord deploy(@PathVariable UUID projectId) {
        return delivery.deployLatestSuccessfulBuild(projectId);
    }

    @PostMapping("/releases")
    @ResponseStatus(HttpStatus.CREATED)
    public DeliveryRecord release(@RequestBody DeliveryService.ReleaseRequest request) {
        return delivery.createRelease(request);
    }

    @PostMapping("/releases/{releaseId}/rollback")
    @ResponseStatus(HttpStatus.CREATED)
    public DeliveryRecord rollback(@PathVariable UUID releaseId) {
        return delivery.requestRollback(releaseId);
    }
}
