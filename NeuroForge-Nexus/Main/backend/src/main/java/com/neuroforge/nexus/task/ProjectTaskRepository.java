package com.neuroforge.nexus.task;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProjectTaskRepository extends JpaRepository<ProjectTask, UUID> {
    @EntityGraph(attributePaths = {"project", "project.manager", "assignee"})
    List<ProjectTask> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"project", "project.manager", "assignee"})
    List<ProjectTask> findByAssigneeIdOrderByCreatedAtDesc(UUID assigneeId);

    @EntityGraph(attributePaths = {"project", "project.manager", "assignee"})
    List<ProjectTask> findByProject_Manager_IdOrderByCreatedAtDesc(UUID managerId);

    List<ProjectTask> findByProjectId(UUID projectId);

    long countByProjectId(UUID projectId);

    long countByProjectIdAndStatus(UUID projectId, TaskStatus status);
}
