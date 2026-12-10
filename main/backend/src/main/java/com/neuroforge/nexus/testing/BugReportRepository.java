package com.neuroforge.nexus.testing;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BugReportRepository extends JpaRepository<BugReport, UUID> {
    @EntityGraph(attributePaths = {"project", "testCase", "execution", "reportedBy", "assignedDeveloper"})
    List<BugReport> findByProjectIdOrderByCreatedAtDesc(UUID projectId);

    @EntityGraph(attributePaths = {"project", "testCase", "execution", "reportedBy", "assignedDeveloper"})
    List<BugReport> findByAssignedDeveloperIdOrderByCreatedAtDesc(UUID developerId);

    @EntityGraph(attributePaths = {"project", "testCase", "execution", "reportedBy", "assignedDeveloper"})
    Optional<BugReport> findById(UUID id);
}
