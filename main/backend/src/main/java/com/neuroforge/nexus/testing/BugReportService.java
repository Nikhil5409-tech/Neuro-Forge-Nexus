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
        List<BugReport> records;
        if (actor.getRole() == com.neuroforge.nexus.user.Role.DEVELOPER) {
            records = bugs.findByAssignedDeveloperIdOrderByCreatedAtDesc(actor.getId()).stream()
                    .filter(bug -> bug.getProject().getId().equals(projectId)).toList();
            if (records.isEmpty()) {
                throw new DomainException(HttpStatus.FORBIDDEN, "No bugs are assigned to you in this project.");
            }
        } else {
            access.requireView(actor, project, null);
            records = bugs.findByProjectIdOrderByCreatedAtDesc(projectId);
        }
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
        boolean tester = access.isAssignedTester(actor, bug.getProject());
        boolean admin = actor.getRole() == com.neuroforge.nexus.user.Role.ADMIN;
        if (admin) {
            // Admins may coordinate the full bug lifecycle.
        } else if (developer) {
            if (status != BugReportStatus.IN_PROGRESS && status != BugReportStatus.FIXED) {
                throw new DomainException(HttpStatus.FORBIDDEN, "Developers can move bugs to In Progress or Fixed.");
            }
        } else if (tester) {
            if (status != BugReportStatus.VERIFIED && status != BugReportStatus.REOPENED && status != BugReportStatus.CLOSED) {
                throw new DomainException(HttpStatus.FORBIDDEN, "Testers can verify, reopen or close bugs.");
            }
        } else {
            throw new DomainException(HttpStatus.FORBIDDEN, "You cannot update this bug.");
        }
        if (status == BugReportStatus.VERIFIED) {
            TestExecution latest = executions.findTopByTestCaseIdOrderByExecutedAtDesc(bug.getTestCase().getId())
                    .orElseThrow(() -> new DomainException(HttpStatus.BAD_REQUEST, "Record a passing retest before verifying this bug."));
            if (latest.getStatus() != TestExecutionStatus.PASS || !latest.getExecutedAt().isAfter(bug.getExecution().getExecutedAt())) {
                throw new DomainException(HttpStatus.BAD_REQUEST, "A new passing test execution is required before verifying this bug.");
            }
        }
        bug.changeStatus(status);
        if ((status == BugReportStatus.FIXED || status == BugReportStatus.REOPENED) && bug.getAssignedDeveloper() != null) {
            notifications.save(new Notification(bug.getAssignedDeveloper(), actor, bug.getExecution().getTestCase().getTask(),
                    status == BugReportStatus.FIXED ? "BUG_FIXED" : "BUG_REOPENED",
                    status == BugReportStatus.FIXED ? "Bug fix ready for retesting" : "Bug reopened",
                    status == BugReportStatus.FIXED
                            ? actor.getFullName() + " marked bug “" + bug.getTitle() + "” as fixed. Please retest."
                            : actor.getFullName() + " reopened bug “" + bug.getTitle() + "”. Please review."));
        }
        if (status == BugReportStatus.FIXED && bug.getReportedBy() != null) {
            notifications.save(new Notification(bug.getReportedBy(), actor, bug.getExecution().getTestCase().getTask(),
                    "BUG_FIXED", "Bug fix ready for retesting", actor.getFullName() + " marked bug “" + bug.getTitle() + "” as fixed. Please retest."));
        }
        return BugReportResponse.from(bug);
    }

}
