package com.neuroforge.milestone2.task;

import com.neuroforge.milestone2.task.dto.AssignmentResponseRequest;
import com.neuroforge.milestone2.task.dto.CreateTaskRequest;
import com.neuroforge.milestone2.task.dto.ReassignTaskRequest;
import com.neuroforge.milestone2.task.dto.TaskHistoryResponse;
import com.neuroforge.milestone2.task.dto.TaskResponse;
import com.neuroforge.milestone2.task.dto.TaskStatusRequest;
import com.neuroforge.milestone2.task.dto.UpdateTaskRequest;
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

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@Valid @RequestBody CreateTaskRequest request) {
        return taskService.create(request);
    }

    @GetMapping
    public Page<TaskResponse> list(
            @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) UUID assigneeId,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) AssignmentResponseStatus assignmentResponseStatus,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID sprintId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return taskService.list(
                projectId,
                assigneeId,
                priority,
                status,
                assignmentResponseStatus,
                search,
                sprintId,
                pageable
        );
    }

    @GetMapping("/{taskId}")
    public TaskResponse get(@PathVariable UUID taskId) {
        return taskService.get(taskId);
    }

    @PutMapping("/{taskId}")
    public TaskResponse update(@PathVariable UUID taskId, @Valid @RequestBody UpdateTaskRequest request) {
        return taskService.update(taskId, request);
    }

    @PutMapping("/{taskId}/assignee")
    public TaskResponse reassign(@PathVariable UUID taskId, @Valid @RequestBody ReassignTaskRequest request) {
        return taskService.reassign(taskId, request);
    }

    @PostMapping("/{taskId}/assignment-response")
    public TaskResponse respondToAssignment(
            @PathVariable UUID taskId,
            @Valid @RequestBody AssignmentResponseRequest request
    ) {
        return taskService.respondToAssignment(taskId, request.decision());
    }

    @PatchMapping("/{taskId}/status")
    public TaskResponse changeStatus(@PathVariable UUID taskId, @Valid @RequestBody TaskStatusRequest request) {
        return taskService.changeStatus(taskId, request.status());
    }

    @DeleteMapping("/{taskId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@PathVariable UUID taskId) {
        taskService.archive(taskId);
    }

    @GetMapping("/{taskId}/history")
    public List<TaskHistoryResponse> history(@PathVariable UUID taskId) {
        return taskService.history(taskId);
    }
}
