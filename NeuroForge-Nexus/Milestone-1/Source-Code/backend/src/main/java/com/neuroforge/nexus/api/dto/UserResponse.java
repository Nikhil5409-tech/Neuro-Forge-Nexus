package com.neuroforge.nexus.api.dto;

import com.neuroforge.nexus.user.User;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String fullName,
        String email,
        String role,
        String status,
        List<String> skills,
        Instant createdAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole().name(),
                user.getStatus().name(),
                user.getSkills().stream().map(skill -> skill.getName()).sorted(String.CASE_INSENSITIVE_ORDER).toList(),
                user.getCreatedAt()
        );
    }
}
