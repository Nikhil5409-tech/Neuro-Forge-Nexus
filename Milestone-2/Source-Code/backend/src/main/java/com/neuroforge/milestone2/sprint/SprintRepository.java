package com.neuroforge.milestone2.sprint;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;

public interface SprintRepository extends JpaRepository<Sprint, UUID>, JpaSpecificationExecutor<Sprint> {
    Optional<Sprint> findByIdAndArchivedAtIsNull(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sprint s where s.id = :id and s.archivedAt is null")
    Optional<Sprint> findActiveByIdForUpdate(@Param("id") UUID id);

    boolean existsByProject_IdAndArchivedAtIsNullAndStatusNot(UUID projectId, SprintStatus status);
}
