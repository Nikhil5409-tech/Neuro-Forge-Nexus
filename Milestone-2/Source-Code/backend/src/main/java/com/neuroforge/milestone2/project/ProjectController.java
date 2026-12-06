package com.neuroforge.milestone2.project;

import com.neuroforge.milestone2.sprint.SprintService;
import com.neuroforge.milestone2.sprint.SprintStatus;
import com.neuroforge.milestone2.sprint.dto.SprintResponse;
import com.neuroforge.milestone2.project.dto.AddProjectMemberRequest;
import com.neuroforge.milestone2.project.dto.CreateProjectRequest;
import com.neuroforge.milestone2.project.dto.ProjectAssignmentResponseRequest;
import com.neuroforge.milestone2.project.dto.ProjectResponse;
import com.neuroforge.milestone2.project.dto.ProjectStatusRequest;
import com.neuroforge.milestone2.project.dto.ReassignProjectManagerRequest;
import com.neuroforge.milestone2.project.dto.UpdateProjectRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {
    private final ProjectService projects;
    private final SprintService sprints;

    public ProjectController(ProjectService projects, SprintService sprints) {
        this.projects = projects;
        this.sprints = sprints;
    }

    @GetMapping
    public List<ProjectResponse> list() {
        return projects.list();
    }

    @GetMapping("/{projectId}")
    public ProjectResponse get(@PathVariable UUID projectId) {
        return projects.get(projectId);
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
    public ProjectResponse create(@Valid @RequestBody CreateProjectRequest request) {
        return projects.create(request);
    }

    @PutMapping("/{projectId}")
    public ProjectResponse update(@PathVariable UUID projectId, @Valid @RequestBody UpdateProjectRequest request) {
        return projects.update(projectId, request);
    }

    @PatchMapping("/{projectId}/status")
    public ProjectResponse updateStatus(
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectStatusRequest request
    ) {
        return projects.updateStatus(projectId, request.status());
    }

    @PatchMapping("/{projectId}/manager")
    public ProjectResponse reassignManager(
            @PathVariable UUID projectId,
            @Valid @RequestBody ReassignProjectManagerRequest request
    ) {
        return projects.reassignManager(projectId, request.managerId());
    }

    @DeleteMapping("/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID projectId) {
        projects.delete(projectId);
    }

    @PatchMapping("/{projectId}/assignment-response")
    public ProjectResponse respond(
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectAssignmentResponseRequest request
    ) {
        return projects.respond(projectId, request.decision());
    }

    @PostMapping("/{projectId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public void addMember(@PathVariable UUID projectId, @Valid @RequestBody AddProjectMemberRequest request) {
        projects.addMember(projectId, request.userId());
    }

    @DeleteMapping("/{projectId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable UUID projectId, @PathVariable UUID userId) {
        projects.removeMember(projectId, userId);
    }
}
