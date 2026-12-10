package com.neuroforge.nexus.testing;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.BugReportRequest;
import com.neuroforge.nexus.api.dto.BugReportResponse;
import com.neuroforge.nexus.notification.Notification;
import com.neuroforge.nexus.notification.NotificationRepository;
import com.neuroforge.nexus.project.ProjectRepository;
import com.neuroforge.nexus.user.User;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
public class BugReportService {
    private final BugReportRepository bugs;
    private final TestCaseRepository testCases;
    private final TestExecutionRepository executions;
    private final ProjectRepository projects;
    private final NotificationRepository notifications;
    private final TestingAccessService access;

    public BugReportService(BugReportRepository bugs, TestCaseRepository testCases, TestExecutionRepository executions,
                            ProjectRepository projects, NotificationRepository notifications, TestingAccessService access) {
        this.bugs = bugs;
        this.testCases = testCases;
        this.executions = executions;
        this.projects = projects;
        this.notifications = notifications;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public List<BugReportResponse> list(UUID projectId) {
        User actor = access.requireUser();
        var project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        access.requireView(actor, project, null);
        List<BugReport> records = actor.getRole() == com.neuroforge.nexus.user.Role.DEVELOPER
                ? bugs.findByAssignedDeveloperIdOrderByCreatedAtDesc(actor.getId()).stream()
                    .filter(bug -> bug.getProject().getId().equals(projectId)).toList()
                : bugs.findByProjectIdOrderByCreatedAtDesc(projectId);
        return records.stream().map(BugReportResponse::from).toList();
    }

    @Transactional
    public BugReportResponse create(BugReportRequest request) {
        User actor = access.requireUser();
        TestCase testCase = testCases.findByIdAndArchivedAtIsNull(request.testCaseId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Test case not found."));
        access.requireTester(actor, testCase.getProject());
        TestExecution execution = executions.findById(request.executionId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Test execution not found."));
        if (!execution.getTestCase().getId().equals(testCase.getId()) || execution.getStatus() != TestExecutionStatus.FAIL) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "A bug report must be linked to a failed execution of this test case.");
        }
        User developer = testCase.getAssignedDeveloper();
        BugReport bug = bugs.save(new BugReport(testCase.getProject(), testCase, execution, actor, developer,
                request.title().trim(), request.description().trim(), request.severity()));
        if (developer != null) {
            notifications.save(new Notification(developer, actor, execution.getTestCase().getTask(),
                    "BUG_REPORTED", "Bug reported", actor.getFullName() + " reported “" + bug.getTitle()
                    + "” for test case “" + testCase.getTitle() + "”."));
        }
        return BugReportResponse.from(bug);
    }

    @Transactional
    public BugReportResponse changeStatus(UUID bugId, BugReportStatus status) {
        User actor = access.requireUser();
        BugReport bug = bugs.findById(bugId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Bug report not found."));
        access.requireView(actor, bug.getProject(), bug.getAssignedDeveloper());
        boolean developer = bug.getAssignedDeveloper() != null && bug.getAssignedDeveloper().getId().equals(actor.getId());
        boolean tester = actor.getRole() == com.neuroforge.nexus.user.Role.TESTER
                && accessIsAssignedTester(actor, bug.getProject().getId());
        boolean admin = actor.getRole() == com.neuroforge.nexus.user.Role.ADMIN;
        if (developer || admin) {
            if (status != BugReportStatus.IN_PROGRESS && status != BugReportStatus.FIXED && status != BugReportStatus.REOPENED) {
                throw new DomainException(HttpStatus.FORBIDDEN, "Developers can move bugs to In Progress or Fixed.");
            }
        } else if (tester || admin) {
            if (status != BugReportStatus.VERIFIED && status != BugReportStatus.REOPENED && status != BugReportStatus.CLOSED) {
                throw new DomainException(HttpStatus.FORBIDDEN, "Testers can verify, reopen or close bugs.");
            }
        } else {
            throw new DomainException(HttpStatus.FORBIDDEN, "You cannot update this bug.");
        }
        BugReportStatus previous = bug.getStatus();
        bug.changeStatus(status);
        if (status == BugReportStatus.FIXED && bug.getReportedBy() != null) {
            notifications.save(new Notification(bug.getReportedBy(), actor, bug.getExecution().getTestCase().getTask(),
                    "BUG_FIXED", "Bug fix ready for retesting", actor.getFullName() + " marked bug “" + bug.getTitle() + "” as fixed. Please retest."));
        }
        return BugReportResponse.from(bug);
    }

    private boolean accessIsAssignedTester(User actor, UUID projectId) {
        return accessIsTesterAssigned(actor, projectId);
    }

    private boolean accessIsTesterAssigned(User actor, UUID projectId) {
        return testerAssignments().existsByProjectIdAndUserId(projectId, actor.getId());
    }

    private com.neuroforge.nexus.project.ProjectTesterAssignmentRepository testerAssignments() {
        try {
            var field = TestingAccessService.class.getDeclaredField("testerAssignments");
            field.setAccessible(true);
            return (com.neuroforge.nexus.project.ProjectTesterAssignmentRepository) field.get(access);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
