package com.neuroforge.nexus.testing;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.project.Project;
import com.neuroforge.nexus.project.ProjectMemberRepository;
import com.neuroforge.nexus.project.ProjectTesterAssignmentRepository;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.user.Role;
import com.neuroforge.nexus.user.User;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class TestingAccessService {
    private final CurrentUser currentUser;
    private final ProjectTesterAssignmentRepository testerAssignments;
    private final ProjectMemberRepository projectMembers;

    public TestingAccessService(CurrentUser currentUser, ProjectTesterAssignmentRepository testerAssignments,
                                ProjectMemberRepository projectMembers) {
        this.currentUser = currentUser;
        this.testerAssignments = testerAssignments;
        this.projectMembers = projectMembers;
    }

    public User requireUser() { return currentUser.require(); }

    public void requireView(User user, Project project, User assignedDeveloper) {
        boolean allowed = switch (user.getRole()) {
            case ADMIN -> true;
            case PROJECT_MANAGER -> project.getManager().getId().equals(user.getId());
            case TESTER -> testerAssignments.existsByProjectIdAndUserId(project.getId(), user.getId());
            case DEVELOPER -> (assignedDeveloper != null && assignedDeveloper.getId().equals(user.getId()))
                    || projectMembers.existsByProjectIdAndUserId(project.getId(), user.getId());
            default -> false;
        };
        if (!allowed) throw new DomainException(HttpStatus.FORBIDDEN, "You cannot access this testing record.");
    }

    public boolean isAssignedTester(User user, Project project) {
        return user.getRole() == Role.TESTER
                && testerAssignments.existsByProjectIdAndUserId(project.getId(), user.getId());
    }

    public void requireTester(User user, Project project) {
        boolean allowed = user.getRole() == Role.ADMIN
                || (user.getRole() == Role.TESTER
                && testerAssignments.existsByProjectIdAndUserId(project.getId(), user.getId()));
        if (!allowed) throw new DomainException(HttpStatus.FORBIDDEN, "Only an assigned Tester or Admin can perform this action.");
    }
}
