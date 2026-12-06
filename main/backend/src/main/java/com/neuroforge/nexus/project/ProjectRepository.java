package com.neuroforge.nexus.project;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID> {
    @EntityGraph(attributePaths = "manager")
    List<Project> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "manager")
    List<Project> findAllByArchivedAtIsNullOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "manager")
    List<Project> findByManagerIdOrderByCreatedAtDesc(UUID managerId);

    @EntityGraph(attributePaths = "manager")
    List<Project> findByManagerIdAndArchivedAtIsNullOrderByCreatedAtDesc(UUID managerId);

    @EntityGraph(attributePaths = "manager")
    Optional<Project> findById(UUID id);

    @EntityGraph(attributePaths = "manager")
    Optional<Project> findByIdAndArchivedAtIsNull(UUID id);

    boolean existsByManager_IdAndArchivedAtIsNullAndWorkspaceStatusNot(UUID managerId,
                                                                        WorkspaceProjectStatus status);
}
