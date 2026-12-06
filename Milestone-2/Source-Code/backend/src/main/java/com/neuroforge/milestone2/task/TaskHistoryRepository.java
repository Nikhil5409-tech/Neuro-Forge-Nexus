package com.neuroforge.milestone2.task;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TaskHistoryRepository extends JpaRepository<TaskHistory, UUID> {
    List<TaskHistory> findByTask_IdOrderByOccurredAtAsc(UUID taskId);
}
