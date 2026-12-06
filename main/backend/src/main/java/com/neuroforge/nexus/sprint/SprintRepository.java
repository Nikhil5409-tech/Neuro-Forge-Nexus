package com.neuroforge.nexus.sprint;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SprintRepository extends JpaRepository<Sprint, UUID> {
    @EntityGraph(attributePaths = {"project", "project.manager"})
    List<Sprint> findByProject_IdAndArchivedAtIsNullOrderByStartDateDesc(UUID projectId);

    @EntityGraph(attributePaths = {"project", "project.manager"})
    List<Sprint> findByArchivedAtIsNullOrderByStartDateDesc();

    @EntityGraph(attributePaths = {"project", "project.manager"})
    Optional<Sprint> findByIdAndArchivedAtIsNull(UUID id);

    boolean existsByProject_IdAndStatusNotAndArchivedAtIsNull(UUID projectId, SprintStatus status);
}
