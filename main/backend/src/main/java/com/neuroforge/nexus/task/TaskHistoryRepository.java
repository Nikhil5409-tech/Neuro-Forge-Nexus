package com.neuroforge.nexus.task;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TaskHistoryRepository extends JpaRepository<TaskHistory, UUID> {
    @EntityGraph(attributePaths = {"actor"})
    List<TaskHistory> findByTaskIdOrderByOccurredAtAsc(UUID taskId);
}
