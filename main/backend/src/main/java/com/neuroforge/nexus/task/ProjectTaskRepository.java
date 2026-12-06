
package com.neuroforge.nexus.task;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectTaskRepository extends JpaRepository<ProjectTask, UUID> {

    @EntityGraph(attributePaths = {"project", "project.manager", "assignee"})
    List<ProjectTask> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"project", "project.manager", "assignee"})
    List<ProjectTask> findByArchivedAtIsNullOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"project", "project.manager", "assignee"})
    List<ProjectTask> findByAssigneeIdOrderByCreatedAtDesc(UUID assigneeId);

    @EntityGraph(attributePaths = {"project", "project.manager", "assignee"})
    List<ProjectTask> findByAssigneeIdAndArchivedAtIsNullOrderByCreatedAtDesc(UUID assigneeId);

    @EntityGraph(attributePaths = {"project", "project.manager", "assignee"})
    List<ProjectTask> findByProject_Manager_IdOrderByCreatedAtDesc(UUID managerId);

    @EntityGraph(attributePaths = {"project", "project.manager", "assignee"})
    List<ProjectTask> findByProject_Manager_IdAndArchivedAtIsNullOrderByCreatedAtDesc(UUID managerId);

    @EntityGraph(attributePaths = {"project", "project.manager", "assignee"})
    Optional<ProjectTask> findByIdAndArchivedAtIsNull(UUID taskId);

    List<ProjectTask> findByProjectId(UUID projectId);

    boolean existsByProjectIdAndAssigneeIdAndArchivedAtIsNull(UUID projectId, UUID assigneeId);

    long countByProjectIdAndArchivedAtIsNull(UUID projectId);

    long countByProjectIdAndArchivedAtIsNullAndWorkflowStatus(UUID projectId, TaskWorkflowStatus status);

    boolean existsByProjectIdAndArchivedAtIsNullAndWorkflowStatusNot(UUID projectId, TaskWorkflowStatus status);

    boolean existsByAssignee_IdAndArchivedAtIsNullAndProject_ArchivedAtIsNullAndWorkflowStatusNot(
            UUID assigneeId, TaskWorkflowStatus status);
}
