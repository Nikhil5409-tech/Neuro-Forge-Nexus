package com.neuroforge.nexus.testing;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface TestExecutionRepository extends JpaRepository<TestExecution, UUID> {
    @EntityGraph(attributePaths = {"testCase", "executedBy"})
    List<TestExecution> findByTestCaseIdOrderByExecutedAtDesc(UUID testCaseId);

    java.util.Optional<TestExecution> findTopByTestCaseIdOrderByExecutedAtDesc(UUID testCaseId);
}
