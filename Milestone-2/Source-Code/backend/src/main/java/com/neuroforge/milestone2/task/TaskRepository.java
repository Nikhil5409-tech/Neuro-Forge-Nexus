package com.neuroforge.milestone2.task;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID>, JpaSpecificationExecutor<Task> {
    Optional<Task> findByIdAndArchivedAtIsNull(UUID id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Task t where t.id = :id and t.archivedAt is null")
    Optional<Task> findActiveByIdForUpdate(@Param("id") UUID id);
    boolean existsByProject_IdAndAssignee_IdAndArchivedAtIsNull(UUID projectId, UUID assigneeId);
    boolean existsByProject_IdAndArchivedAtIsNullAndStatusNot(UUID projectId, TaskStatus status);
    boolean existsByAssignee_IdAndArchivedAtIsNullAndProject_ArchivedAtIsNull(UUID assigneeId);
    boolean existsByAssignee_IdAndArchivedAtIsNullAndProject_ArchivedAtIsNullAndStatusNot(
            UUID assigneeId,
            TaskStatus status
    );
}
