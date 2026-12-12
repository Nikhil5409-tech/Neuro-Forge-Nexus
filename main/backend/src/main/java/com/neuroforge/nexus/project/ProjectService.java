package com.neuroforge.nexus.project;

import com.neuroforge.nexus.api.DomainException;
import com.neuroforge.nexus.api.dto.ProjectAssignmentHistoryResponse;
import com.neuroforge.nexus.api.dto.ProjectAssignmentResponseRequest;
import com.neuroforge.nexus.api.dto.ProjectMemberResponse;
import com.neuroforge.nexus.api.dto.ProjectDevOpsAssignmentResponse;
import com.neuroforge.nexus.api.dto.ProjectTesterAssignmentResponse;
import com.neuroforge.nexus.api.dto.ProjectRequest;
import com.neuroforge.nexus.api.dto.ProjectResponse;
import com.neuroforge.nexus.api.dto.ProjectUpdateRequest;
import com.neuroforge.nexus.notification.Notification;
import com.neuroforge.nexus.notification.NotificationRepository;
import com.neuroforge.nexus.security.CurrentUser;
import com.neuroforge.nexus.task.ProjectTask;
import com.neuroforge.nexus.task.ProjectTaskRepository;
import com.neuroforge.nexus.sprint.SprintRepository;
import com.neuroforge.nexus.sprint.SprintStatus;
import com.neuroforge.nexus.task.TaskWorkflowStatus;
import com.neuroforge.nexus.user.AccountStatus;
import com.neuroforge.nexus.user.Role;
import com.neuroforge.nexus.user.User;
import com.neuroforge.nexus.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class ProjectService {
    private final ProjectRepository projects;
    private final ProjectTaskRepository tasks;
    private final UserRepository users;
    private final NotificationRepository notifications;
    private final ProjectMemberRepository members;
    private final ProjectDevOpsAssignmentRepository devopsAssignments;
    private final ProjectTesterAssignmentRepository testerAssignments;
    private final ProjectAssignmentHistoryRepository assignmentHistory;
    private final SprintRepository sprints;
    private final CurrentUser currentUser;

    public ProjectService(
            ProjectRepository projects,
            ProjectTaskRepository tasks,
            UserRepository users,
            NotificationRepository notifications,
            ProjectMemberRepository members,
            ProjectDevOpsAssignmentRepository devopsAssignments,
            ProjectTesterAssignmentRepository testerAssignments,
            ProjectAssignmentHistoryRepository assignmentHistory,
            SprintRepository sprints,
            CurrentUser currentUser
    ) {
        this.projects = projects;
        this.tasks = tasks;
        this.users = users;
        this.notifications = notifications;
        this.members = members;
        this.devopsAssignments = devopsAssignments;
        this.testerAssignments = testerAssignments;
        this.assignmentHistory = assignmentHistory;
        this.sprints = sprints;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> visibleProjects() {
        User user = currentUser.require();
        List<Project> visible = switch (user.getRole()) {
            case ADMIN -> projects.findAllByArchivedAtIsNullOrderByCreatedAtDesc();
            case PROJECT_MANAGER -> projects.findByManagerIdAndArchivedAtIsNullOrderByCreatedAtDesc(user.getId());
            case DEVELOPER -> {
                List<Project> visibleProjects = new ArrayList<>(tasks.findByAssigneeIdOrderByCreatedAtDesc(user.getId())
                        .stream().map(ProjectTask::getProject).toList());
                members.findByUserIdOrderByAddedAtDesc(user.getId()).stream()
                        .map(ProjectMember::getProject).forEach(visibleProjects::add);
                yield visibleProjects.stream()
                        .filter(project -> project.getArchivedAt() == null)
                        .distinct().toList();
            }
            case TESTER -> testerAssignments.findByUserIdOrderByAssignedAtDesc(user.getId()).stream()
                    .map(ProjectTesterAssignment::getProject)
                    .filter(project -> project.getArchivedAt() == null)
                    .distinct().toList();
            case DEVOPS_ENGINEER -> devopsAssignments.findByUserIdOrderByAssignedAtDesc(user.getId()).stream()
                    .map(ProjectDevOpsAssignment::getProject)
                    .filter(project -> project.getArchivedAt() == null)
                    .distinct().toList();
        };
        return visible.stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(UUID projectId) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectAccess(actor, project);
        return response(project);
    }

    @Transactional
    public ProjectResponse create(ProjectRequest request) {
        if (request.deadline().isBefore(request.startDate())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "The deadline cannot be before the start date.");
        }
        User admin = currentUser.require();
        User manager = users.findById(request.managerId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project manager not found."));
        if (manager.getRole() != Role.PROJECT_MANAGER || manager.getStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Choose an approved project manager.");
        }
        Project project = projects.save(new Project(
                request.name().trim(),
                request.description().trim(),
                request.startDate(),
                request.deadline(),
                request.repositoryUrl(),
                manager,
                admin
        ));
        assignmentHistory.save(new ProjectAssignmentHistory(project, null, manager, admin));
        notifications.save(new Notification(
                manager,
                admin,
                "PROJECT_ASSIGNED",
                "A project is ready for you",
                admin.getFullName() + " assigned “" + project.getName() + "” to you. Review it in your projects."
        ));
        return response(project);
    }

    @Transactional
    public ProjectResponse update(UUID projectId, ProjectUpdateRequest request) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectManagerOrAdmin(actor, project);
        validateDates(request.startDate(), request.expectedEndDate());
        boolean invalidatesTasks = tasks.findByProjectId(projectId).stream()
                .filter(task -> task.getArchivedAt() == null)
                .anyMatch(task -> task.getStartDate() != null && task.getStartDate().isBefore(request.startDate())
                        || task.getDeadline().isAfter(request.expectedEndDate()));
        if (invalidatesTasks) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Update or archive active tasks before changing the project dates.");
        }
        if (actor.getRole() == Role.ADMIN && request.repositoryUrl() != null) {
            project.updateRepositoryUrl(request.repositoryUrl().trim());
        } else if (request.repositoryUrl() != null && !request.repositoryUrl().equals(project.getRepositoryUrl())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Only administrators can change the GitHub repository URL.");
        }
        project.updateDetails(request.name().trim(), request.description().trim(),
                request.startDate(), request.expectedEndDate());
        notifyProject(project, actor, "PROJECT_UPDATED", "Project updated",
                actor.getFullName() + " updated “" + project.getName() + "”.");
        return response(project);
    }

    @Transactional
    public ProjectResponse updateWorkspaceStatus(UUID projectId, WorkspaceProjectStatus nextStatus) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireLifecyclePermission(actor, project);
        WorkspaceProjectStatus previous = project.getWorkspaceStatus();
        if (!WorkspaceProjectStatus.allowsTransition(previous, nextStatus)) {
            throw new DomainException(HttpStatus.CONFLICT, "The requested project status transition is not allowed.");
        }
        if (nextStatus == WorkspaceProjectStatus.COMPLETED) {
            requireAllTasksComplete(projectId);
            requireAllSprintsComplete(projectId);
        }
        project.changeWorkspaceStatus(nextStatus);
        notifyProject(project, actor, "PROJECT_STATUS_CHANGED", "Project status updated",
                actor.getFullName() + " changed project status from " + previous + " to " + nextStatus + ".");
        return response(project);
    }

    @Transactional
    public void archive(UUID projectId) {
        User actor = currentUser.require();
        if (actor.getRole() != Role.ADMIN) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Only administrators can archive projects.");
        }
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        if (project.getWorkspaceStatus() != WorkspaceProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "Complete the project before archiving it.");
        }
        requireAllTasksComplete(projectId);
        requireAllSprintsComplete(projectId);
        project.archive(actor);
        notifyProject(project, actor, "PROJECT_ARCHIVED", "Project archived",
                actor.getFullName() + " archived “" + project.getName() + "”.");
    }

    @Transactional
    public ProjectResponse acknowledge(UUID projectId) {
        User manager = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        if (!project.getManager().getId().equals(manager.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You cannot acknowledge a project assigned to another manager.");
        }
        if (project.isAcknowledged()) {
            throw new DomainException(HttpStatus.CONFLICT, "This project has already been acknowledged.");
        }
        project.acknowledge();
        notifications.save(new Notification(
                project.getCreatedBy(),
                manager,
                "PROJECT_ACKNOWLEDGED",
                "Project acknowledged",
                manager.getFullName() + " acknowledged “" + project.getName() + "”."
        ));
        return response(project);
    }

    @Transactional
    public ProjectResponse respondToAssignment(UUID projectId, ProjectAssignmentResponseRequest.Decision decision) {
        User manager = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        if (manager.getRole() != Role.PROJECT_MANAGER || !project.getManager().getId().equals(manager.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You cannot respond to another manager's project assignment.");
        }
        if (project.getWorkspaceStatus() == WorkspaceProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "A completed project assignment cannot be changed.");
        }
        if (project.getAssignmentStatus() != ProjectAssignmentStatus.ASSIGNED) {
            throw new DomainException(HttpStatus.CONFLICT, "This project assignment has already received a response.");
        }
        ProjectAssignmentStatus responseStatus = decision == ProjectAssignmentResponseRequest.Decision.ACCEPTED
                ? ProjectAssignmentStatus.ACCEPTED : ProjectAssignmentStatus.DECLINED;
        project.respondToAssignment(responseStatus);
        notifications.save(new Notification(
                project.getCreatedBy(), manager, "PROJECT_ASSIGNMENT_" + responseStatus.name(),
                "Project assignment " + responseStatus.name().toLowerCase(),
                manager.getFullName() + " " + responseStatus.name().toLowerCase() + " “" + project.getName() + "”."
        ));
        return response(project);
    }

    @Transactional
    public ProjectResponse reassignManager(UUID projectId, UUID managerId) {
        User admin = currentUser.require();
        if (admin.getRole() != Role.ADMIN) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Only administrators can reassign project managers.");
        }
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        if (project.getWorkspaceStatus() == WorkspaceProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "A completed project cannot be reassigned.");
        }
        User nextManager = users.findById(managerId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project manager not found."));
        if (nextManager.getRole() != Role.PROJECT_MANAGER || nextManager.getStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Choose an approved project manager.");
        }
        User previousManager = project.getManager();
        if (previousManager.getId().equals(nextManager.getId())) {
            throw new DomainException(HttpStatus.CONFLICT, "The project is already assigned to this manager.");
        }
        project.reassignManager(nextManager);
        assignmentHistory.save(new ProjectAssignmentHistory(project, previousManager, nextManager, admin));
        notifications.save(new Notification(nextManager, admin, "PROJECT_MANAGER_REASSIGNED", "Project reassigned",
                admin.getFullName() + " assigned “" + project.getName() + "” to you."));
        notifications.save(new Notification(previousManager, admin, "PROJECT_MANAGER_REASSIGNED", "Project reassigned",
                "“" + project.getName() + "” has been reassigned to " + nextManager.getFullName() + "."));
        return response(project);
    }

    @Transactional(readOnly = true)
    public List<ProjectMemberResponse> members(UUID projectId) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectAccess(actor, project);
        return members.findByProjectIdOrderByAddedAtAsc(projectId).stream().map(ProjectMemberResponse::from).toList();
    }

    @Transactional
    public ProjectMemberResponse addMember(UUID projectId, UUID userId) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectManagerOrAdmin(actor, project);
        if (project.getWorkspaceStatus() == WorkspaceProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "Members cannot be added to a completed project.");
        }
        User developer = users.findById(userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Developer not found."));
        if (developer.getRole() != Role.DEVELOPER || developer.getStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Only approved developers can join a project.");
        }
        if (members.existsByProjectIdAndUserId(projectId, userId)) {
            throw new DomainException(HttpStatus.CONFLICT, "This developer is already a project member.");
        }
        ProjectMember member = members.save(new ProjectMember(project, developer, actor));
        notifications.save(new Notification(developer, actor, "PROJECT_MEMBER_ADDED", "Added to project",
                actor.getFullName() + " added you to “" + project.getName() + "”."));
        return ProjectMemberResponse.from(member);
    }

    @Transactional
    public void removeMember(UUID projectId, UUID userId) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectManagerOrAdmin(actor, project);
        ProjectMember member = members.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project member not found."));
        if (tasks.existsByProjectIdAndAssigneeIdAndArchivedAtIsNull(projectId, userId)) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Reassign or archive all active tasks for this developer before removing project membership.");
        }
        members.delete(member);
        notifications.save(new Notification(member.getUser(), actor, "PROJECT_MEMBER_REMOVED", "Removed from project",
                actor.getFullName() + " removed you from “" + project.getName() + "”."));
    }

    @Transactional(readOnly = true)
    public List<ProjectDevOpsAssignmentResponse> devopsAssignees(UUID projectId) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectManagerOrAdmin(actor, project);
        return devopsAssignments.findByProjectIdOrderByAssignedAtAsc(projectId).stream()
                .map(ProjectDevOpsAssignmentResponse::from).toList();
    }

    @Transactional
    public ProjectDevOpsAssignmentResponse assignDevOpsEngineer(UUID projectId, UUID userId) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectManagerOrAdmin(actor, project);
        if (project.getWorkspaceStatus() == WorkspaceProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "A DevOps Engineer cannot be assigned to a completed project.");
        }
        User engineer = users.findById(userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "DevOps Engineer not found."));
        if (engineer.getRole() != Role.DEVOPS_ENGINEER || engineer.getStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Choose an approved DevOps Engineer.");
        }
        if (devopsAssignments.existsByProjectIdAndUserId(projectId, userId)) {
            throw new DomainException(HttpStatus.CONFLICT, "This DevOps Engineer is already assigned to the project.");
        }
        ProjectDevOpsAssignment assignment = devopsAssignments.save(
                new ProjectDevOpsAssignment(project, engineer, actor));
        notifications.save(new Notification(engineer, actor, "PROJECT_DEVOPS_ASSIGNED", "DevOps project assigned",
                actor.getFullName() + " assigned you to “" + project.getName() + "”. Open the project to access its GitHub repository."));
        return ProjectDevOpsAssignmentResponse.from(assignment);
    }

    @Transactional
    public void removeDevOpsEngineer(UUID projectId, UUID userId) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectManagerOrAdmin(actor, project);
        ProjectDevOpsAssignment assignment = devopsAssignments.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "DevOps assignment not found."));
        devopsAssignments.delete(assignment);
        notifications.save(new Notification(assignment.getUser(), actor, "PROJECT_DEVOPS_REMOVED",
                "DevOps project access removed",
                actor.getFullName() + " removed your DevOps access to “" + project.getName() + "”."));
    }

    @Transactional(readOnly = true)
    public List<ProjectTesterAssignmentResponse> testerAssignees(UUID projectId) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectManagerOrAdmin(actor, project);
        return testerAssignments.findByProjectIdOrderByAssignedAtAsc(projectId).stream()
                .map(ProjectTesterAssignmentResponse::from).toList();
    }

    @Transactional
    public ProjectTesterAssignmentResponse assignTester(UUID projectId, UUID userId) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectManagerOrAdmin(actor, project);
        if (project.getWorkspaceStatus() == WorkspaceProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "A Tester cannot be assigned to a completed project.");
        }
        User tester = users.findById(userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Tester not found."));
        if (tester.getRole() != Role.TESTER || tester.getStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Choose an approved Tester.");
        }
        if (testerAssignments.existsByProjectIdAndUserId(projectId, userId)) {
            throw new DomainException(HttpStatus.CONFLICT, "This Tester is already assigned to the project.");
        }
        ProjectTesterAssignment assignment = testerAssignments.save(
                new ProjectTesterAssignment(project, tester, actor));
        notifications.save(new Notification(tester, actor, "PROJECT_TESTER_ASSIGNED", "Testing project assigned",
                actor.getFullName() + " assigned you to “" + project.getName() + "”. Open the project to access its GitHub repository."));
        return ProjectTesterAssignmentResponse.from(assignment);
    }

    @Transactional
    public void removeTester(UUID projectId, UUID userId) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectManagerOrAdmin(actor, project);
        ProjectTesterAssignment assignment = testerAssignments.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Tester assignment not found."));
        testerAssignments.delete(assignment);
        notifications.save(new Notification(assignment.getUser(), actor, "PROJECT_TESTER_REMOVED",
                "Testing project access removed",
                actor.getFullName() + " removed your Tester access to “" + project.getName() + "”."));
    }

    @Transactional(readOnly = true)
    public List<ProjectAssignmentHistoryResponse> assignmentHistory(UUID projectId) {
        User actor = currentUser.require();
        Project project = projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectAccess(actor, project);
        return assignmentHistory.findByProjectIdOrderByChangedAtAsc(projectId).stream()
                .map(ProjectAssignmentHistoryResponse::from).toList();
    }

    private ProjectResponse response(Project project) {
        long count = tasks.countByProjectIdAndArchivedAtIsNull(project.getId());
        long completed = tasks.countByProjectIdAndArchivedAtIsNullAndWorkflowStatus(
                project.getId(), com.neuroforge.nexus.task.TaskWorkflowStatus.DONE);
        return ProjectResponse.from(project, count, completed);
    }

    private static void requireAdmin(User actor) {
        if (actor.getRole() != Role.ADMIN) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Only administrators can manage project role assignments.");
        }
    }

    private void requireProjectAccess(User actor, Project project) {
        if (actor.getRole() == Role.ADMIN) return;
        if (actor.getRole() == Role.PROJECT_MANAGER && project.getManager().getId().equals(actor.getId())) return;
        if (actor.getRole() == Role.DEVELOPER
                && members.existsByProjectIdAndUserId(project.getId(), actor.getId())) {
            return;
        }
        if (actor.getRole() == Role.DEVOPS_ENGINEER
                && devopsAssignments.existsByProjectIdAndUserId(project.getId(), actor.getId())) {
            return;
        }
        if (actor.getRole() == Role.TESTER
                && testerAssignments.existsByProjectIdAndUserId(project.getId(), actor.getId())) {
            return;
        }
        throw new DomainException(HttpStatus.FORBIDDEN, "You do not have access to this project.");
    }

    private static void requireProjectManagerOrAdmin(User actor, Project project) {
        if (actor.getRole() == Role.ADMIN) return;
        if (actor.getRole() != Role.PROJECT_MANAGER || !project.getManager().getId().equals(actor.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You can only manage projects assigned to you.");
        }
        if (!project.isAcknowledged()) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Accept the project assignment before managing this project.");
        }
    }

    private void requireLifecyclePermission(User actor, Project project) {
        if (actor.getRole() == Role.ADMIN) return;
        if (actor.getRole() != Role.PROJECT_MANAGER || !project.getManager().getId().equals(actor.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN,
                    "Only an administrator or the assigned project manager can change project status.");
        }
        if (project.getAssignmentStatus() != ProjectAssignmentStatus.ACCEPTED) {
            throw new DomainException(HttpStatus.FORBIDDEN,
                    "Accept the project assignment before changing project status.");
        }
    }

    private void requireAllTasksComplete(UUID projectId) {
        if (tasks.existsByProjectIdAndArchivedAtIsNullAndWorkflowStatusNot(projectId, TaskWorkflowStatus.DONE)) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Complete or archive all unfinished tasks before completing the project.");
        }
    }

    private void requireAllSprintsComplete(UUID projectId) {
        if (sprints.existsByProject_IdAndStatusNotAndArchivedAtIsNull(projectId, SprintStatus.COMPLETED)) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Complete or archive all planned and active sprints before completing the project.");
        }
    }

    private static void validateDates(java.time.LocalDate startDate, java.time.LocalDate expectedEndDate) {
        if (expectedEndDate.isBefore(startDate)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Expected end date cannot be before the start date.");
        }
    }

    private void notifyProject(Project project, User actor, String eventType, String title, String message) {
        Map<UUID, User> recipients = new LinkedHashMap<>();
        recipients.put(project.getManager().getId(), project.getManager());
        recipients.put(project.getCreatedBy().getId(), project.getCreatedBy());
        members.findByProjectIdOrderByAddedAtAsc(project.getId()).stream()
                .map(ProjectMember::getUser)
                .forEach(user -> recipients.put(user.getId(), user));
        recipients.values().stream()
                .filter(user -> !user.getId().equals(actor.getId()))
                .forEach(user -> notifications.save(new Notification(user, actor, eventType, title, message)));
    }
}
