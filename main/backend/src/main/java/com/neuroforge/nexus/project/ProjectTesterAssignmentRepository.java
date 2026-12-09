package com.neuroforge.nexus.project;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectTesterAssignmentRepository extends JpaRepository<ProjectTesterAssignment, UUID> {
    @EntityGraph(attributePaths = {"user", "assignedBy"})
    List<ProjectTesterAssignment> findByProjectIdOrderByAssignedAtAsc(UUID projectId);

    @EntityGraph(attributePaths = {"project", "user"})
    List<ProjectTesterAssignment> findByUserIdOrderByAssignedAtDesc(UUID userId);

    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);

    Optional<ProjectTesterAssignment> findByProjectIdAndUserId(UUID projectId, UUID userId);
}
