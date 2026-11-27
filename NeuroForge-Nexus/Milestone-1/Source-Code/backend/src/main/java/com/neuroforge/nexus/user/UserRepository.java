package com.neuroforge.nexus.user;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmail(String email);

    @EntityGraph(attributePaths = "skills")
    List<User> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "skills")
    List<User> findByRoleAndStatusOrderByFullNameAsc(Role role, AccountStatus status);
}
