package com.neuroforge.nexus.project;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProjectAssignmentHistoryRepository extends JpaRepository<ProjectAssignmentHistory, UUID> {
    @EntityGraph(attributePaths = {"previousManager", "newManager", "changedBy"})
    List<ProjectAssignmentHistory> findByProjectIdOrderByChangedAtAsc(UUID projectId);
}
