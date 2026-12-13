package com.neuroforge.nexus.project;

import com.neuroforge.nexus.api.dto.ProjectRequest;
import com.neuroforge.nexus.api.dto.ProjectAssignmentHistoryResponse;
import com.neuroforge.nexus.api.dto.ProjectAssignmentResponseRequest;
import com.neuroforge.nexus.api.dto.ProjectManagerRequest;
import com.neuroforge.nexus.api.dto.ProjectMemberRequest;
import com.neuroforge.nexus.api.dto.ProjectMemberResponse;
import com.neuroforge.nexus.api.dto.ProjectDevOpsAssignmentResponse;
import com.neuroforge.nexus.api.dto.ProjectTesterAssignmentResponse;
import com.neuroforge.nexus.api.dto.ProjectResponse;
import com.neuroforge.nexus.api.dto.ProjectUpdateRequest;
import com.neuroforge.nexus.api.dto.ProjectWorkspaceStatusRequest;
import com.neuroforge.nexus.api.dto.SprintResponse;
import com.neuroforge.nexus.sprint.SprintService;
import com.neuroforge.nexus.sprint.SprintStatus;
import org.springframework.context.ApplicationEventPublisher;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {
    private final ProjectService projects;
    private final SprintService sprints;
    private final ApplicationEventPublisher events;

    public ProjectController(
            ProjectService projects,
            SprintService sprints,
            ApplicationEventPublisher events
    ) {
        this.projects = projects;
        this.sprints = sprints;
        this.events = events;
    }

    @GetMapping
    public List<ProjectResponse> list() {
        return projects.visibleProjects();
    }

    @GetMapping("/{projectId}")
    public ProjectResponse get(@PathVariable UUID projectId) {
        return projects.get(projectId);
    }

    @PutMapping("/{projectId}")
    public ProjectResponse update(
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectUpdateRequest request
    ) {
        ProjectResponse previous = projects.get(projectId);
        ProjectResponse updated = projects.update(projectId, request);
        if (!Objects.equals(previous.repositoryUrl(), updated.repositoryUrl())
                && updated.repositoryUrl() != null
                && !updated.repositoryUrl().isBlank()) {
            events.publishEvent(new ProjectCiProvisioningRequested(
                    updated.id(),
                    updated.repositoryUrl()
            ));
            return projects.get(projectId);
        }
        return updated;
    }

    @PatchMapping("/{projectId}/status")
    public ProjectResponse updateWorkspaceStatus(
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectWorkspaceStatusRequest request
    ) {
        return projects.updateWorkspaceStatus(projectId, request.status());
    }

    @DeleteMapping("/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@PathVariable UUID projectId) {
        projects.archive(projectId);
    }

    @GetMapping("/{projectId}/sprints")
    public Page<SprintResponse> sprints(
            @PathVariable UUID projectId,
            @RequestParam(required = false) SprintStatus status,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20, sort = "startDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return sprints.list(projectId, status, search, pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectResponse create(@Valid @RequestBody ProjectRequest request) {
        ProjectResponse created = projects.create(request);
        if (created.repositoryUrl() != null && !created.repositoryUrl().isBlank()) {
            events.publishEvent(new ProjectCiProvisioningRequested(
                    created.id(),
                    created.repositoryUrl()
            ));
            return projects.get(created.id());
        }
        return created;
    }

    @PostMapping("/{projectId}/ci/provision")
    public ProjectResponse retryCiProvisioning(@PathVariable UUID projectId) {
        ProjectResponse project = projects.get(projectId);
        if (project.repositoryUrl() == null || project.repositoryUrl().isBlank()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Add a GitHub repository URL before configuring CI."
            );
        }
        events.publishEvent(new ProjectCiProvisioningRequested(
                project.id(),
                project.repositoryUrl()
        ));
        return projects.get(projectId);
    }

    @PatchMapping("/{projectId}/acknowledge")
    public ProjectResponse acknowledge(@PathVariable UUID projectId) {
        return projects.acknowledge(projectId);
    }

    @PatchMapping("/{projectId}/assignment-response")
    public ProjectResponse respondToAssignment(
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectAssignmentResponseRequest request
    ) {
        return projects.respondToAssignment(projectId, request.decision());
    }

    @PutMapping("/{projectId}/manager")
    public ProjectResponse reassignManager(
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectManagerRequest request
    ) {
        return projects.reassignManager(projectId, request.managerId());
    }

    @PatchMapping("/{projectId}/manager")
    public ProjectResponse reassignManagerPatch(
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectManagerRequest request
    ) {
        return projects.reassignManager(projectId, request.managerId());
    }

    @GetMapping("/{projectId}/members")
    public List<ProjectMemberResponse> members(@PathVariable UUID projectId) {
        return projects.members(projectId);
    }

    @PostMapping("/{projectId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectMemberResponse addMember(
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectMemberRequest request
    ) {
        return projects.addMember(projectId, request.userId());
    }

    @DeleteMapping("/{projectId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable UUID projectId, @PathVariable UUID userId) {
        projects.removeMember(projectId, userId);
    }

    @GetMapping("/{projectId}/devops-assignees")
    public List<ProjectDevOpsAssignmentResponse> devopsAssignees(@PathVariable UUID projectId) {
        return projects.devopsAssignees(projectId);
    }

    @PostMapping("/{projectId}/devops-assignees")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDevOpsAssignmentResponse assignDevOpsEngineer(
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectMemberRequest request
    ) {
        return projects.assignDevOpsEngineer(projectId, request.userId());
    }

    @DeleteMapping("/{projectId}/devops-assignees/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeDevOpsEngineer(@PathVariable UUID projectId, @PathVariable UUID userId) {
        projects.removeDevOpsEngineer(projectId, userId);
    }

    @GetMapping("/{projectId}/tester-assignees")
    public List<ProjectTesterAssignmentResponse> testerAssignees(@PathVariable UUID projectId) {
        return projects.testerAssignees(projectId);
    }

    @PostMapping("/{projectId}/tester-assignees")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectTesterAssignmentResponse assignTester(
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectMemberRequest request
    ) {
        return projects.assignTester(projectId, request.userId());
    }

    @DeleteMapping("/{projectId}/tester-assignees/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeTester(@PathVariable UUID projectId, @PathVariable UUID userId) {
        projects.removeTester(projectId, userId);
    }

    @GetMapping("/{projectId}/assignment-history")
    public List<ProjectAssignmentHistoryResponse> assignmentHistory(@PathVariable UUID projectId) {
        return projects.assignmentHistory(projectId);
    }
}