package com.neuroforge.milestone2.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface UserApprovalRepository extends JpaRepository<UserApproval, UUID> {
}
