package com.neuroforge.nexus.sprint;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SprintTaskRepository extends JpaRepository<SprintTask, UUID> {
    @EntityGraph(attributePaths = {"task", "task.project", "task.assignee"})
    List<SprintTask> findBySprint_IdAndSprint_ArchivedAtIsNullOrderByTask_CreatedAtDesc(UUID sprintId);

    @EntityGraph(attributePaths = {"sprint", "task"})
    Optional<SprintTask> findBySprint_IdAndTask_Id(UUID sprintId, UUID taskId);

    boolean existsByTask_Id(UUID taskId);

    @EntityGraph(attributePaths = {"sprint", "task"})
    Optional<SprintTask> findByTask_IdAndSprint_ArchivedAtIsNull(UUID taskId);

    void deleteBySprint_Id(UUID sprintId);
}
