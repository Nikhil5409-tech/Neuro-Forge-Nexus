package com.neuroforge.milestone2.user;

import com.neuroforge.milestone2.user.dto.AccountStatusRequest;
import com.neuroforge.milestone2.user.dto.RoleUpdateRequest;
import com.neuroforge.milestone2.user.dto.UserResponse;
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
@RequestMapping("/api/admin/users")
public class AdminController {
    private final UserService users;

    public AdminController(UserService users) {
        this.users = users;
    }

    @GetMapping
    public List<UserResponse> list() {
        return users.allUsers();
    }

    @PatchMapping("/{userId}/status")
    public UserResponse updateStatus(
            @PathVariable UUID userId,
            @Valid @RequestBody AccountStatusRequest request
    ) {
        return users.updateStatus(userId, request.status(), request.note());
    }

    @PatchMapping("/{userId}/role")
    public UserResponse updateRole(@PathVariable UUID userId, @Valid @RequestBody RoleUpdateRequest request) {
        return users.updateRole(userId, request.role());
    }
}
