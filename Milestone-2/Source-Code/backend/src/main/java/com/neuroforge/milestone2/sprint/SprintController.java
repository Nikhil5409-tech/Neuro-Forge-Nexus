package com.neuroforge.milestone2.sprint;

import com.neuroforge.milestone2.sprint.dto.CreateSprintRequest;
import com.neuroforge.milestone2.sprint.dto.SprintProgressResponse;
import com.neuroforge.milestone2.sprint.dto.SprintResponse;
import com.neuroforge.milestone2.sprint.dto.SprintStatusRequest;
import com.neuroforge.milestone2.sprint.dto.SprintTaskRequest;
import com.neuroforge.milestone2.sprint.dto.UpdateSprintRequest;
import com.neuroforge.milestone2.task.dto.TaskResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/sprints")
public class SprintController {
    private final SprintService sprints;

    public SprintController(SprintService sprints) {
        this.sprints = sprints;
    }

    @GetMapping
    public Page<SprintResponse> list(
            @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) SprintStatus status,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20, sort = "startDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return sprints.list(projectId, status, search, pageable);
    }

    @GetMapping("/{sprintId}")
    public SprintResponse get(@PathVariable UUID sprintId) {
        return sprints.get(sprintId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SprintResponse create(@Valid @RequestBody CreateSprintRequest request) {
        return sprints.create(request);
    }

    @PutMapping("/{sprintId}")
    public SprintResponse update(
            @PathVariable UUID sprintId,
            @Valid @RequestBody UpdateSprintRequest request
    ) {
        return sprints.update(sprintId, request);
    }

    @PatchMapping("/{sprintId}/status")
    public SprintResponse changeStatus(
            @PathVariable UUID sprintId,
            @Valid @RequestBody SprintStatusRequest request
    ) {
        return sprints.changeStatus(sprintId, request.status());
    }

    @DeleteMapping("/{sprintId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@PathVariable UUID sprintId) {
        sprints.archive(sprintId);
    }

    @GetMapping("/{sprintId}/progress")
    public SprintProgressResponse progress(@PathVariable UUID sprintId) {
        return sprints.progress(sprintId);
    }

    @GetMapping("/{sprintId}/tasks")
    public Page<TaskResponse> tasks(
            @PathVariable UUID sprintId,
            @PageableDefault(size = 20, sort = "task.createdAt", direction = Sort.Direction.DESC)
            Pageable pageable
    ) {
        return sprints.tasks(sprintId, pageable);
    }

    @PostMapping("/{sprintId}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public SprintResponse addTask(
            @PathVariable UUID sprintId,
            @Valid @RequestBody SprintTaskRequest request
    ) {
        return sprints.addTask(sprintId, request.taskId());
    }

    @DeleteMapping("/{sprintId}/tasks/{taskId}")
    public SprintResponse removeTask(@PathVariable UUID sprintId, @PathVariable UUID taskId) {
        return sprints.removeTask(sprintId, taskId);
    }
}
