package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.project.ProjectMember;

import java.time.Instant;
import java.util.UUID;

public record ProjectMemberResponse(UUID userId, String fullName, String email, Instant addedAt, String addedByName) {
    public static ProjectMemberResponse from(ProjectMember member) {
        return new ProjectMemberResponse(
                member.getUser().getId(),
                member.getUser().getFullName(),
                member.getUser().getEmail(),
                member.getAddedAt(),
                member.getAddedBy().getFullName()
        );
    }
}
