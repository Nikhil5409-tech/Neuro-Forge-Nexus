package com.neuroforge.milestone2.project;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProjectAssignmentHistoryRepository extends JpaRepository<ProjectAssignmentHistory, UUID> {
}
