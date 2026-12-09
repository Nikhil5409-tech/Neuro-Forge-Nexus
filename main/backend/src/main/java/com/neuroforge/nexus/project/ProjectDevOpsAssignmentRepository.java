package com.neuroforge.nexus.project;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectDevOpsAssignmentRepository extends JpaRepository<ProjectDevOpsAssignment, UUID> {
    @EntityGraph(attributePaths = {"user", "assignedBy"})
    List<ProjectDevOpsAssignment> findByProjectIdOrderByAssignedAtAsc(UUID projectId);

    @EntityGraph(attributePaths = {"project", "user"})
    List<ProjectDevOpsAssignment> findByUserIdOrderByAssignedAtDesc(UUID userId);

    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);

    Optional<ProjectDevOpsAssignment> findByProjectIdAndUserId(UUID projectId, UUID userId);

    void deleteByProjectIdAndUserId(UUID projectId, UUID userId);
}
