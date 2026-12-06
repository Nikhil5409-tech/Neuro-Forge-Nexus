package com.neuroforge.nexus.project;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID> {
    @EntityGraph(attributePaths = {"user", "addedBy"})
    List<ProjectMember> findByProjectIdOrderByAddedAtAsc(UUID projectId);

    @EntityGraph(attributePaths = {"project", "user"})
    List<ProjectMember> findByUserIdOrderByAddedAtDesc(UUID userId);

    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);

    boolean existsByUser_IdAndProject_ArchivedAtIsNullAndProject_WorkspaceStatusNot(
            UUID userId, WorkspaceProjectStatus status);

    Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId);

    void deleteByProjectIdAndUserId(UUID projectId, UUID userId);
}
