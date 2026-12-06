package com.neuroforge.milestone2.task.dto;

import com.neuroforge.milestone2.task.TaskPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateTaskRequest(
        @NotBlank @Size(max = 160) String title,
        @NotBlank @Size(max = 4000) String description,
        @NotNull TaskPriority priority,
        @NotNull LocalDate startDate,
        @NotNull LocalDate dueDate
) {
}
