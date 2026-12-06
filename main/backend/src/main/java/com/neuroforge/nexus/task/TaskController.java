package com.neuroforge.nexus.task;

import com.neuroforge.nexus.api.dto.TaskRequest;
import com.neuroforge.nexus.api.dto.TaskResponse;
import com.neuroforge.nexus.api.dto.TaskResponseRequest;
import com.neuroforge.nexus.api.dto.TaskAssignmentResponseRequest;
import com.neuroforge.nexus.api.dto.TaskHistoryResponse;
import com.neuroforge.nexus.api.dto.TaskReassignmentRequest;
import com.neuroforge.nexus.api.dto.TaskUpdateRequest;
import com.neuroforge.nexus.api.dto.TaskWorkflowStatusRequest;
import com.neuroforge.nexus.api.dto.WorkspaceTaskResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
import java.util.UUID;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskService tasks;

    public TaskController(TaskService tasks) {
        this.tasks = tasks;
    }

    @GetMapping
    public List<TaskResponse> list() {
        return tasks.visibleTasks();
    }

    @GetMapping(params = "page")
    public Page<WorkspaceTaskResponse> workspaceList(
            @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) UUID assigneeId,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) TaskWorkflowStatus status,
            @RequestParam(required = false) AssignmentResponseStatus assignmentResponseStatus,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID sprintId,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable
    ) {
        return tasks.workspaceTasks(
                projectId, assigneeId, priority, status, assignmentResponseStatus, search, sprintId, pageable
        );
    }

    @GetMapping("/{taskId}")
    public WorkspaceTaskResponse get(@PathVariable UUID taskId) {
        return tasks.get(taskId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@Valid @RequestBody TaskRequest request) {
        return tasks.create(request);
    }

    @PatchMapping("/{taskId}/response")
    public TaskResponse respond(@PathVariable UUID taskId, @Valid @RequestBody TaskResponseRequest request) {
        return tasks.respond(taskId, request.status());
    }

    @PutMapping("/{taskId}")
    public WorkspaceTaskResponse update(@PathVariable UUID taskId, @Valid @RequestBody TaskUpdateRequest request) {
        return tasks.update(taskId, request);
    }

    @PutMapping("/{taskId}/assignee")
    public WorkspaceTaskResponse reassign(
            @PathVariable UUID taskId,
            @Valid @RequestBody TaskReassignmentRequest request
    ) {
        return tasks.reassign(taskId, request);
    }

    @PostMapping("/{taskId}/assignment-response")
    public WorkspaceTaskResponse respondToAssignment(
            @PathVariable UUID taskId,
            @Valid @RequestBody TaskAssignmentResponseRequest request
    ) {
        return tasks.respondToAssignment(taskId, request.decision());
    }

    @PatchMapping("/{taskId}/status")
    public WorkspaceTaskResponse changeStatus(
            @PathVariable UUID taskId,
            @Valid @RequestBody TaskWorkflowStatusRequest request
    ) {
        return tasks.changeWorkflowStatus(taskId, request);
    }

    @DeleteMapping("/{taskId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@PathVariable UUID taskId) {
        tasks.archive(taskId);
    }

    @GetMapping("/{taskId}/history")
    public List<TaskHistoryResponse> history(@PathVariable UUID taskId) {
        return tasks.history(taskId);
    }
}
