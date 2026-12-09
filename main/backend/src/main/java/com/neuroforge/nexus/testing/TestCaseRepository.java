package com.neuroforge.nexus.testing;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TestCaseRepository extends JpaRepository<TestCase, UUID> {
    @EntityGraph(attributePaths = {"project", "createdBy"})
    List<TestCase> findByProjectIdAndArchivedAtIsNullOrderByCreatedAtDesc(UUID projectId);

    @EntityGraph(attributePaths = {"project", "createdBy"})
    Optional<TestCase> findByIdAndArchivedAtIsNull(UUID id);
}
