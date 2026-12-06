package com.neuroforge.milestone2.project;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID> {
    List<ProjectMember> findByUser_IdOrderByProject_CreatedAtDesc(UUID userId);
    List<ProjectMember> findByProject_Id(UUID projectId);
    Optional<ProjectMember> findByProject_IdAndUser_Id(UUID projectId, UUID userId);
    boolean existsByProject_IdAndUser_Id(UUID projectId, UUID userId);
    boolean existsByUser_IdAndProject_ArchivedAtIsNull(UUID userId);
}
