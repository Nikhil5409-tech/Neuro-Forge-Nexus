package com.neuroforge.nexus.cicd;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface DeliveryRecordRepository extends JpaRepository<DeliveryRecord, UUID> {
    List<DeliveryRecord> findAllByOrderByCreatedAtDesc();
    List<DeliveryRecord> findByProjectIdInOrderByCreatedAtDesc(List<UUID> projectIds);
    List<DeliveryRecord> findByProjectIdAndKindOrderByCreatedAtDesc(UUID projectId, DeliveryRecord.Kind kind);
    List<DeliveryRecord> findByProjectIdOrderByCreatedAtDesc(UUID projectId);
    boolean existsByRepositoryAndRunIdAndKindAndStageName(String repository, Long runId,
        DeliveryRecord.Kind kind, String stageName);
}
