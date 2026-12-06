package com.neuroforge.milestone2.project;

import com.neuroforge.milestone2.exception.DomainException;
import com.neuroforge.milestone2.project.dto.CreateProjectRequest;
import com.neuroforge.milestone2.project.dto.ProjectAssignmentResponseRequest;
import com.neuroforge.milestone2.project.dto.ProjectResponse;
import com.neuroforge.milestone2.project.dto.UpdateProjectRequest;
import com.neuroforge.milestone2.security.CurrentUser;
import com.neuroforge.milestone2.sprint.SprintRepository;
import com.neuroforge.milestone2.sprint.SprintStatus;
import com.neuroforge.milestone2.task.TaskRepository;
import com.neuroforge.milestone2.task.TaskStatus;
import com.neuroforge.milestone2.user.AccountStatus;
import com.neuroforge.milestone2.user.Role;
import com.neuroforge.milestone2.user.User;
import com.neuroforge.milestone2.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class ProjectService {
    private final ProjectRepository projects;
    private final ProjectAssignmentRepository assignments;
    private final ProjectMemberRepository members;
    private final ProjectAssignmentHistoryRepository assignmentHistory;
    private final TaskRepository tasks;
    private final UserRepository users;
    private final CurrentUser currentUser;
    private final SprintRepository sprints;

    public ProjectService(
            ProjectRepository projects,
            ProjectAssignmentRepository assignments,
            ProjectMemberRepository members,
            ProjectAssignmentHistoryRepository assignmentHistory,
            TaskRepository tasks,
            UserRepository users,
            CurrentUser currentUser,
            SprintRepository sprints
    ) {
        this.projects = projects;
        this.assignments = assignments;
        this.members = members;
        this.assignmentHistory = assignmentHistory;
        this.tasks = tasks;
        this.users = users;
        this.currentUser = currentUser;
        this.sprints = sprints;
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> list() {
        User actor = currentUser.requireApproved();
        return switch (actor.getRole()) {
            case ADMIN -> projects.findAllByArchivedAtIsNullOrderByCreatedAtDesc().stream().map(this::response).toList();
            case PROJECT_MANAGER -> assignments.findByManager_IdOrderByAssignedAtDesc(actor.getId()).stream()
                    .map(ProjectAssignment::getProject).filter(project -> project.getArchivedAt() == null)
                    .map(this::response).toList();
            case DEVELOPER -> members.findByUser_IdOrderByProject_CreatedAtDesc(actor.getId()).stream()
                    .map(ProjectMember::getProject).filter(project -> project.getArchivedAt() == null)
                    .map(this::response).toList();
            case TESTER, DEVOPS_ENGINEER -> List.of();
        };
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(UUID projectId) {
        User actor = currentUser.requireApproved();
        Project project = findProject(projectId);
        requireProjectAccess(actor, project);
        return response(project);
    }

    @Transactional
    public ProjectResponse create(CreateProjectRequest request) {
        User admin = requireRole(Role.ADMIN);
        validateDates(request.startDate(), request.expectedEndDate());
        User manager = users.findByIdForUpdate(request.managerId())
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project manager not found."));
        if (manager.getRole() != Role.PROJECT_MANAGER || manager.getAccountStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Choose an approved project manager.");
        }
        Project project = projects.save(new Project(
                request.name().trim(),
                request.description().trim(),
                request.startDate(),
                request.expectedEndDate(),
                admin
        ));
        assignments.save(new ProjectAssignment(project, manager, admin));
        return response(project);
    }

    @Transactional
    public ProjectResponse update(UUID projectId, UpdateProjectRequest request) {
        User actor = currentUser.requireApproved();
        Project project = projects.findActiveByIdForUpdate(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectManagerOrAdmin(actor, project);
        validateDates(request.startDate(), request.expectedEndDate());
        project.update(request.name().trim(), request.description().trim(), request.startDate(), request.expectedEndDate());
        return response(project);
    }

    @Transactional
    public void delete(UUID projectId) {
        User admin = requireRole(Role.ADMIN);
        Project project = projects.findActiveByIdForUpdate(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        if (project.getStatus() != ProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "Complete the project before archiving it.");
        }
        if (tasks.existsByProject_IdAndArchivedAtIsNullAndStatusNot(projectId, TaskStatus.DONE)) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Complete or archive all unfinished tasks before archiving the project.");
        }
        project.archive(admin);
    }

    @Transactional
    public ProjectResponse updateStatus(UUID projectId, ProjectStatus nextStatus) {
        User actor = currentUser.requireApproved();
        Project project = projects.findActiveByIdForUpdate(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireLifecyclePermission(actor, project);

        ProjectStatus previousStatus = project.getStatus();
        boolean validTransition = previousStatus == ProjectStatus.PLANNED && nextStatus == ProjectStatus.ACTIVE
                || previousStatus == ProjectStatus.ACTIVE && nextStatus == ProjectStatus.COMPLETED
                || previousStatus == ProjectStatus.COMPLETED && nextStatus == ProjectStatus.ACTIVE;
        if (!validTransition) {
            throw new DomainException(HttpStatus.CONFLICT, "The requested project status transition is not allowed.");
        }
        if (nextStatus == ProjectStatus.COMPLETED
                && tasks.existsByProject_IdAndArchivedAtIsNullAndStatusNot(projectId, TaskStatus.DONE)) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Complete or archive all unfinished tasks before completing the project.");
        }
        if (nextStatus == ProjectStatus.COMPLETED
                && sprints.existsByProject_IdAndArchivedAtIsNullAndStatusNot(projectId, SprintStatus.COMPLETED)) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Complete or archive all planned and active sprints before completing the project.");
        }
        project.changeStatus(nextStatus);
        return response(project);
    }

    @Transactional
    public ProjectResponse reassignManager(UUID projectId, UUID managerId) {
        User admin = requireRole(Role.ADMIN);
        Project project = projects.findActiveByIdForUpdate(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        ProjectAssignment assignment = assignments.findByProject_Id(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project assignment not found."));
        UUID previousManagerId = assignment.getManager().getId();
        if (previousManagerId.equals(managerId)) {
            throw new DomainException(HttpStatus.CONFLICT, "The project is already assigned to this manager.");
        }
        User previousManager;
        User nextManager;
        if (previousManagerId.compareTo(managerId) < 0) {
            previousManager = users.findByIdForUpdate(previousManagerId)
                    .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project manager not found."));
            nextManager = users.findByIdForUpdate(managerId)
                    .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project manager not found."));
        } else {
            nextManager = users.findByIdForUpdate(managerId)
                    .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project manager not found."));
            previousManager = users.findByIdForUpdate(previousManagerId)
                    .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project manager not found."));
        }
        if (nextManager.getRole() != Role.PROJECT_MANAGER
                || nextManager.getAccountStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Choose an approved project manager.");
        }
        assignmentHistory.save(new ProjectAssignmentHistory(project, previousManager, nextManager, admin));
        assignment.reassign(nextManager, admin);
        return response(project);
    }

    @Transactional
    public ProjectResponse respond(UUID projectId, ProjectAssignmentResponseRequest.Decision decision) {
        User manager = requireRole(Role.PROJECT_MANAGER);
        Project project = projects.findActiveByIdForUpdate(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        ProjectAssignment assignment = assignments.findByProject_Id(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project assignment not found."));
        if (!assignment.getManager().getId().equals(manager.getId())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You cannot respond to another manager's project assignment.");
        }
        if (project.getStatus() == ProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "A completed project assignment cannot be changed.");
        }
        if (assignment.getResponseStatus() != ProjectAssignment.ResponseStatus.ASSIGNED) {
            throw new DomainException(HttpStatus.CONFLICT, "This project assignment has already received a response.");
        }
        assignment.respond(decision == ProjectAssignmentResponseRequest.Decision.ACCEPTED
                ? ProjectAssignment.ResponseStatus.ACCEPTED
                : ProjectAssignment.ResponseStatus.DECLINED);
        return response(project);
    }

    @Transactional
    public void addMember(UUID projectId, UUID userId) {
        User manager = currentUser.requireApproved();
        Project project = projects.findActiveByIdForUpdate(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectManagerOrAdmin(manager, project);
        if (project.getStatus() == ProjectStatus.COMPLETED) {
            throw new DomainException(HttpStatus.CONFLICT, "Members cannot be added to a completed project.");
        }
        User developer = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Developer not found."));
        if (developer.getRole() != Role.DEVELOPER || developer.getAccountStatus() != AccountStatus.APPROVED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Only approved developers can join a project.");
        }
        if (members.existsByProject_IdAndUser_Id(projectId, userId)) {
            throw new DomainException(HttpStatus.CONFLICT, "This developer is already a project member.");
        }
        members.save(new ProjectMember(project, developer, manager));
    }

    @Transactional
    public void removeMember(UUID projectId, UUID userId) {
        User actor = currentUser.requireApproved();
        Project project = projects.findActiveByIdForUpdate(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
        requireProjectManagerOrAdmin(actor, project);
        ProjectMember member = members.findByProject_IdAndUser_Id(projectId, userId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project member not found."));
        if (tasks.existsByProject_IdAndAssignee_IdAndArchivedAtIsNull(projectId, userId)) {
            throw new DomainException(HttpStatus.CONFLICT,
                    "Reassign or archive all tasks assigned to this developer before removing project membership.");
        }
        members.delete(member);
    }

    private Project findProject(UUID projectId) {
        return projects.findByIdAndArchivedAtIsNull(projectId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Project not found."));
    }

    private ProjectResponse response(Project project) {
        return assignments.findByProject_Id(project.getId())
                .map(assignment -> ProjectResponse.from(
                        project,
                        assignment.getManager().getFullName(),
                        assignment.getResponseStatus().name()
                ))
                .orElseGet(() -> ProjectResponse.from(project, null, null));
    }

    private void requireProjectAccess(User actor, Project project) {
        if (actor.getRole() == Role.ADMIN) return;
        if (actor.getRole() == Role.PROJECT_MANAGER
                && assignments.findByProject_Id(project.getId())
                .map(assignment -> assignment.getManager().getId().equals(actor.getId())).orElse(false)) return;
        if (actor.getRole() == Role.DEVELOPER
                && members.existsByProject_IdAndUser_Id(project.getId(), actor.getId())) return;
        throw new DomainException(HttpStatus.FORBIDDEN, "You do not have access to this project.");
    }

    private void requireProjectManagerOrAdmin(User actor, Project project) {
        if (actor.getRole() == Role.ADMIN) return;
        if (actor.getRole() == Role.PROJECT_MANAGER
                && assignments.findByProject_Id(project.getId())
                .map(assignment -> assignment.getManager().getId().equals(actor.getId())).orElse(false)) return;
        throw new DomainException(HttpStatus.FORBIDDEN, "You can only manage projects assigned to you.");
    }

    private void requireLifecyclePermission(User actor, Project project) {
        if (actor.getRole() == Role.ADMIN) return;
        if (actor.getRole() != Role.PROJECT_MANAGER) {
            throw new DomainException(HttpStatus.FORBIDDEN,
                    "Only an administrator or the assigned project manager can change project status.");
        }
        ProjectAssignment assignment = assignments.findByProject_Id(project.getId())
                .filter(value -> value.getManager().getId().equals(actor.getId()))
                .orElseThrow(() -> new DomainException(HttpStatus.FORBIDDEN,
                        "You can only change the status of projects assigned to you."));
        if (assignment.getResponseStatus() != ProjectAssignment.ResponseStatus.ACCEPTED) {
            throw new DomainException(HttpStatus.FORBIDDEN,
                    "Accept the project assignment before changing project status.");
        }
    }

    private User requireRole(Role role) {
        User actor = currentUser.requireApproved();
        if (actor.getRole() != role) {
            throw new DomainException(HttpStatus.FORBIDDEN, "You do not have permission to perform this action.");
        }
        return actor;
    }

    private static void validateDates(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Expected end date cannot be before the start date.");
        }
    }
}
