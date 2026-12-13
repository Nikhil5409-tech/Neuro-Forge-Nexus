package com.neuroforge.nexus.cicd;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cicd/github")
public class GitHubRepositoryController {

    private final GitHubRepositoryService repositoryService;

    public GitHubRepositoryController(
            GitHubRepositoryService repositoryService
    ) {
        this.repositoryService = repositoryService;
    }

    @PostMapping("/verify")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RepositoryVerificationResponse> verify(
            @Valid @RequestBody RepositoryVerificationRequest request
    ) {
        GitHubRepositoryService.RepositoryInfo repository =
                repositoryService.verifyRepository(request.repositoryUrl());

        return ResponseEntity.ok(new RepositoryVerificationResponse(
                true,
                repository.fullName(),
                repository.defaultBranch(),
                repository.isPrivate(),
                "GitHub App can access this repository."
        ));
    }

    @PostMapping("/provision")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<GitHubRepositoryService.ProvisioningResult> provision(
            @Valid @RequestBody RepositoryVerificationRequest request
    ) {
        return ResponseEntity.ok(
                repositoryService.provisionCi(request.repositoryUrl())
        );
    }

    public record RepositoryVerificationRequest(
            @NotBlank String repositoryUrl
    ) { }

    public record RepositoryVerificationResponse(
            boolean accessible,
            String repository,
            String defaultBranch,
            boolean isPrivate,
            String message
    ) { }
}