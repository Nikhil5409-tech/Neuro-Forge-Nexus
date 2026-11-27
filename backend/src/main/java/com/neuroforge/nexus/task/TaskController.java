package com.neuroforge.nexus.task;

import com.neuroforge.nexus.api.dto.TaskRequest;
import com.neuroforge.nexus.api.dto.TaskResponse;
import com.neuroforge.nexus.api.dto.TaskResponseRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@Valid @RequestBody TaskRequest request) {
        return tasks.create(request);
    }

    @PatchMapping("/{taskId}/response")
    public TaskResponse respond(@PathVariable UUID taskId, @Valid @RequestBody TaskResponseRequest request) {
        return tasks.respond(taskId, request.status());
    }
}
