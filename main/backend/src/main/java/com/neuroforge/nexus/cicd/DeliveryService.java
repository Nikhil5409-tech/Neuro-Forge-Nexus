package com.neuroforge.nexus.cicd;

import com.neuroforge.nexus.api.dto.ProjectResponse;
import com.neuroforge.nexus.project.ProjectService;
import com.neuroforge.nexus.project.ProjectRepository;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.user.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class DeliveryService {
    private final DeliveryRecordRepository records;
    private final ProjectService projects;
    private final ProjectRepository projectRepository;
    private final CurrentUser currentUser;
    private final BuildRepository builds;
    private final RenderDeploymentClient render;

    public DeliveryService(DeliveryRecordRepository records, ProjectService projects, ProjectRepository projectRepository,
                           CurrentUser currentUser, BuildRepository builds, RenderDeploymentClient render) {
        this.records=records; this.projects=projects; this.projectRepository=projectRepository;
        this.currentUser=currentUser; this.builds=builds; this.render=render;
    }

    @Transactional
    public List<DeliveryRecord> list(UUID projectId) {
        List<UUID> visible=projects.visibleProjects().stream().map(ProjectResponse::id).toList();
        if (projectId != null && !visible.contains(projectId))
            throw new org.springframework.security.access.AccessDeniedException("Project access denied.");
        List<DeliveryRecord> result = projectId == null
            ? records.findByProjectIdInOrderByCreatedAtDesc(visible)
            : records.findByProjectIdOrderByCreatedAtDesc(projectId);
        syncPendingDeployments(result);
        return result;
    }

    @Transactional
    public DeliveryRecord deployLatestSuccessfulBuild(UUID projectId) {
        requireOperator();
        ProjectResponse project=projects.visibleProjects().stream().filter(p->p.id().equals(projectId))
            .findFirst().orElseThrow(()->new EntityNotFoundException("Project not found."));
        String repository=project.repositoryUrl();
        if (repository == null || repository.isBlank())
            throw new IllegalStateException("Link a GitHub repository to this project before deploying.");
        Build build=builds.findFirstByRepositoryAndStatusOrderByCreatedAtDesc(repository, Build.Status.SUCCESS)
            .orElseGet(()->builds.findAllByOrderByCreatedAtDesc().stream()
                .filter(b->RenderDeploymentClient.normalize(b.getRepository()).equals(RenderDeploymentClient.normalize(repository)))
                .filter(b->b.getStatus()==Build.Status.SUCCESS).findFirst()
                .orElseThrow(()->new IllegalStateException("A successful CI build is required before deployment.")));
        String serviceId=render.serviceIdFor(repository);
        var response=render.triggerDeploy(serviceId, build.getCommitSha());
        String deployId=response.path("id").asText("");
        if (deployId.isBlank()) throw new IllegalStateException("Render accepted no deploy ID. Check the Render API response.");
        String status=response.path("status").asText("created");
        DeliveryRecord record=new DeliveryRecord(DeliveryRecord.Kind.DEPLOYMENT,
            mapRenderStatus(status), project.id(), repository, build.getRunId(), null,
            build.getCommitSha().substring(0, Math.min(12, build.getCommitSha().length())),
            "production", build.getCommitSha(), null, null,
            "Render deployment " + status + " (deploy " + deployId + ").", isTerminal(status) ? Instant.now() : null);
        record.setRenderDeployId(deployId);
        return records.save(record);
    }

    private void syncPendingDeployments(List<DeliveryRecord> items) {
        for (DeliveryRecord record : items) {
            if ((record.getKind()!=DeliveryRecord.Kind.DEPLOYMENT && record.getKind()!=DeliveryRecord.Kind.ROLLBACK) || record.getRenderDeployId()==null
                    || (record.getStatus()!=DeliveryRecord.Status.PENDING && record.getStatus()!=DeliveryRecord.Status.RUNNING)) continue;
            try {
                String serviceId=render.serviceIdFor(record.getRepository());
                var remote=render.getDeploy(serviceId, record.getRenderDeployId());
                String remoteStatus=remote.path("status").asText("created");
                DeliveryRecord.Status next=mapRenderStatus(remoteStatus);
                if (next!=DeliveryRecord.Status.PENDING && next!=DeliveryRecord.Status.RUNNING) {
                    record.complete(next, "Render deployment " + remoteStatus + ".", Instant.now());
                    records.save(record);
                }
            } catch (RuntimeException ignored) {
                // A transient Render API outage must not hide delivery history.
            }
        }
    }

    private static DeliveryRecord.Status mapRenderStatus(String status) {
        return switch (status.toLowerCase(Locale.ROOT)) {
            case "live" -> DeliveryRecord.Status.SUCCESS;
            case "build_failed", "update_failed", "pre_deploy_failed", "canceled" -> DeliveryRecord.Status.FAILURE;
            case "deactivated" -> DeliveryRecord.Status.SKIPPED;
            case "created", "queued" -> DeliveryRecord.Status.PENDING;
            default -> DeliveryRecord.Status.RUNNING;
        };
    }

    private static boolean isTerminal(String status) {
        DeliveryRecord.Status mapped=mapRenderStatus(status);
        return mapped==DeliveryRecord.Status.SUCCESS || mapped==DeliveryRecord.Status.FAILURE || mapped==DeliveryRecord.Status.SKIPPED;
    }

    @Transactional
    public DeliveryRecord recordStage(StageReport report) {
        var project = projectForRepository(report.repository());
        if (records.existsByRepositoryAndRunIdAndKindAndStageName(report.repository(), report.runId(),
                DeliveryRecord.Kind.STAGE, report.stageName())) {
            return records.findAllByOrderByCreatedAtDesc().stream()
                .filter(r -> r.getKind()==DeliveryRecord.Kind.STAGE && report.repository().equals(r.getRepository())
                    && report.runId().equals(r.getRunId()) && report.stageName().equals(r.getStageName()))
                .findFirst().orElseThrow();
        }
        return records.save(new DeliveryRecord(DeliveryRecord.Kind.STAGE, report.status(), project.getId(),
            report.repository(), report.runId(), report.stageName(), null, null, report.commitSha(),
            null, null, report.message(), report.completedAt()));
    }

    @Transactional
    public DeliveryRecord recordDeployment(DeploymentReport report) {
        var project=projectForRepository(report.repository());
        return records.save(new DeliveryRecord(DeliveryRecord.Kind.DEPLOYMENT, report.status(), project.getId(),
            report.repository(), report.runId(), null, report.version(), report.environment(),
            report.commitSha(), null, null, report.message(), report.completedAt()));
    }

    @Transactional
    public DeliveryRecord createRelease(ReleaseRequest request) {
        requireOperator();
        if (request.version() == null || request.version().isBlank())
            throw new IllegalArgumentException("Release version is required.");
        ProjectResponse project=projects.visibleProjects().stream().filter(p->p.id().equals(request.projectId()))
            .findFirst().orElseThrow(()->new EntityNotFoundException("Project not found."));
        DeliveryRecord deployment=records.findByProjectIdAndKindOrderByCreatedAtDesc(project.id(), DeliveryRecord.Kind.DEPLOYMENT)
            .stream().filter(r->r.getStatus()==DeliveryRecord.Status.SUCCESS)
            .filter(r->r.getRenderDeployId()!=null && !r.getRenderDeployId().isBlank())
            .findFirst()
            .orElseThrow(()->new IllegalStateException("A successful deployment of this version is required before release."));
        return records.save(new DeliveryRecord(DeliveryRecord.Kind.RELEASE, DeliveryRecord.Status.SUCCESS,
            project.id(), deployment.getRepository(), deployment.getRunId(), null, request.version(),
            deployment.getEnvironment(), deployment.getSourceCommit(), request.releaseNotes(),
            deployment.getId(), "Release recorded from a successful deployment.", Instant.now()));
    }

    @Transactional
    public DeliveryRecord requestRollback(UUID releaseId) {
        requireRollbackOperator();
        DeliveryRecord release=records.findById(releaseId)
            .filter(r->r.getKind()==DeliveryRecord.Kind.RELEASE)
            .orElseThrow(()->new EntityNotFoundException("Release not found."));
        boolean visible=projects.visibleProjects().stream().anyMatch(p->p.id().equals(release.getProjectId()));
        if (!visible) throw new org.springframework.security.access.AccessDeniedException("Project access denied.");
        DeliveryRecord target=records.findById(release.getTargetRecordId())
            .orElseThrow(()->new EntityNotFoundException("The release's deployment record was not found."));
        if (target.getRenderDeployId()==null || target.getRenderDeployId().isBlank())
            throw new IllegalStateException("This release has no Render deployment ID, so it cannot be rolled back automatically.");
        String serviceId=render.serviceIdFor(release.getRepository());
        var response=render.rollback(serviceId, target.getRenderDeployId());
        String rollbackDeployId=response.path("id").asText("");
        if (rollbackDeployId.isBlank()) throw new IllegalStateException("Render did not return a rollback deployment ID.");
        DeliveryRecord rollback=new DeliveryRecord(DeliveryRecord.Kind.ROLLBACK, mapRenderStatus(response.path("status").asText("created")),
            release.getProjectId(), release.getRepository(), release.getRunId(), null, release.getVersion(),
            release.getEnvironment(), target.getSourceCommit(), null, release.getId(),
            "Render rollback triggered to previous deploy " + target.getRenderDeployId() + ".", null);
        rollback.setRenderDeployId(rollbackDeployId);
        return records.save(rollback);
    }

    // CI callbacks authenticate with the repository webhook secret rather than a user JWT.
    // Resolve the repository directly and never rely on CurrentUser in this path.
    private com.neuroforge.nexus.project.Project projectForRepository(String repository) {
        return projectRepository.findAllByArchivedAtIsNullOrderByCreatedAtDesc().stream()
            .filter(p->normalize(p.getRepositoryUrl()).equals(normalize(repository)))
            .findFirst().orElseThrow(()->new EntityNotFoundException("No active project is linked to this repository."));
    }
    private void requireOperator() {
        Role role=currentUser.require().getRole();
        if (role!=Role.ADMIN && role!=Role.DEVOPS_ENGINEER)
            throw new org.springframework.security.access.AccessDeniedException("Only Admin or DevOps can deploy and create releases.");
    }
    private void requireRollbackOperator() {
        Role role=currentUser.require().getRole();
        if (role!=Role.DEVELOPER && role!=Role.DEVOPS_ENGINEER)
            throw new org.springframework.security.access.AccessDeniedException("Only Developers or DevOps Engineers can request a rollback.");
    }
    private static String normalize(String value) {
        if(value==null)return "";
        return value.trim().replaceFirst("(?i)^https?://(www\\.)?github\\.com/","")
            .replaceFirst("(?i)\\.git$","").replaceFirst("/$","").toLowerCase(Locale.ROOT);
    }
    public record StageReport(String repository, Long runId, String commitSha, String stageName,
                              DeliveryRecord.Status status, String message, Instant completedAt) {}
    public record DeploymentReport(String repository, Long runId, String commitSha, String version,
                                   String environment, DeliveryRecord.Status status, String message,
                                   Instant completedAt) {}
    public record ReleaseRequest(UUID projectId, String version, String releaseNotes) {}
}
