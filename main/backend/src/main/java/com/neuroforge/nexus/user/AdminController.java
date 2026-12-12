package com.neuroforge.nexus.user;

import com.neuroforge.nexus.api.dto.StatusRequest;
import com.neuroforge.nexus.api.dto.RoleRequest;
import com.neuroforge.nexus.api.dto.UserResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class AdminController {
    private final AdminService admin;

    public AdminController(AdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/admin/users")
    public List<UserResponse> users() {
        return admin.allUsers().stream().map(UserResponse::from).toList();
    }

    @PatchMapping("/admin/users/{userId}/status")
    public UserResponse review(@PathVariable UUID userId, @Valid @RequestBody StatusRequest request) {
        return admin.review(userId, request.status());
    }

    @PatchMapping("/admin/users/{userId}/role")
    public UserResponse updateRole(@PathVariable UUID userId, @Valid @RequestBody RoleRequest request) {
        return admin.updateRole(userId, request.role());
    }

    @GetMapping("/developers")
    public List<UserResponse> developers() {
        return admin.approvedDevelopers().stream().map(UserResponse::from).toList();
    }

    @GetMapping("/testers")
    public List<UserResponse> testers() {
        return admin.approvedTesters().stream().map(UserResponse::from).toList();
    }

    @GetMapping("/devops-engineers")
    public List<UserResponse> devOpsEngineers() {
        return admin.approvedDevOpsEngineers().stream().map(UserResponse::from).toList();
    }
}
