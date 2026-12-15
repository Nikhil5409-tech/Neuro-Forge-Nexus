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

    public DeliveryService(DeliveryRecordRepository records, ProjectService projects, ProjectRepository projectRepository, CurrentUser currentUser) {
        this.records=records; this.projects=projects; this.projectRepository=projectRepository; this.currentUser=currentUser;
    }

    @Transactional(readOnly=true)
    public List<DeliveryRecord> list(UUID projectId) {
        List<UUID> visible=projects.visibleProjects().stream().map(ProjectResponse::id).toList();
        if (projectId != null && !visible.contains(projectId))
            throw new org.springframework.security.access.AccessDeniedException("Project access denied.");
        return projectId == null
            ? records.findByProjectIdInOrderByCreatedAtDesc(visible)
            : records.findByProjectIdOrderByCreatedAtDesc(projectId);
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
            .filter(r->request.version().equals(r.getVersion())).findFirst()
            .orElseThrow(()->new IllegalStateException("A successful deployment of this version is required before release."));
        return records.save(new DeliveryRecord(DeliveryRecord.Kind.RELEASE, DeliveryRecord.Status.SUCCESS,
            project.id(), deployment.getRepository(), deployment.getRunId(), null, request.version(),
            deployment.getEnvironment(), deployment.getSourceCommit(), request.releaseNotes(),
            deployment.getId(), "Release recorded from a successful deployment.", Instant.now()));
    }

    @Transactional
    public DeliveryRecord requestRollback(UUID releaseId) {
        requireOperator();
        DeliveryRecord release=records.findById(releaseId)
            .filter(r->r.getKind()==DeliveryRecord.Kind.RELEASE)
            .orElseThrow(()->new EntityNotFoundException("Release not found."));
        boolean visible=projects.visibleProjects().stream().anyMatch(p->p.id().equals(release.getProjectId()));
        if (!visible) throw new org.springframework.security.access.AccessDeniedException("Project access denied.");
        return records.save(new DeliveryRecord(DeliveryRecord.Kind.ROLLBACK, DeliveryRecord.Status.REQUESTED,
            release.getProjectId(), release.getRepository(), release.getRunId(), null, release.getVersion(),
            release.getEnvironment(), release.getSourceCommit(), null, release.getId(),
            "Rollback requested. Configure a deployment provider to restore this version.", null));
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
            throw new org.springframework.security.access.AccessDeniedException("Only Admin or DevOps can manage releases and rollback requests.");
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
