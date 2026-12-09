package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.task.ProjectTask;

import java.util.UUID;

public record TestCaseTaskOption(
        UUID id,
        String title,
        String description,
        UUID developerId,
        String developerName
) {
    public static TestCaseTaskOption from(ProjectTask task) {
        return new TestCaseTaskOption(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getAssignee().getId(),
                task.getAssignee().getFullName()
        );
    }
}
