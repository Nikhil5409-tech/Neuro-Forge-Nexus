package com.neuroforge.milestone2.project;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectAssignmentRepository extends JpaRepository<ProjectAssignment, UUID> {
    List<ProjectAssignment> findByManager_IdOrderByAssignedAtDesc(UUID managerId);
    Optional<ProjectAssignment> findByProject_Id(UUID projectId);
    boolean existsByManager_IdAndProject_ArchivedAtIsNull(UUID managerId);
}
