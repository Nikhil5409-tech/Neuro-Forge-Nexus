
package com.neuroforge.nexus.cicd;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BuildRepository extends JpaRepository<Build, UUID> {

    Optional<Build> findByRepositoryAndRunIdAndRunAttempt(
            String repository,
            Long runId,
            Integer runAttempt
    );

    boolean existsByRepositoryAndRunIdAndRunAttempt(
            String repository,
            Long runId,
            Integer runAttempt
    );

    List<Build> findAllByOrderByCreatedAtDesc();

    Optional<Build> findFirstByRepositoryAndStatusOrderByCreatedAtDesc(String repository, Build.Status status);

    List<Build> findByStatusOrderByCreatedAtDesc(
            Build.Status status
    );
}
