import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { EMPTY, expand, map, reduce } from 'rxjs';
import { AuthSessionService } from './auth-session.service';
import type {
  Page,
  ProjectAssignmentHistory,
  ProjectMember,
  ProjectDevOpsAssignment,
  ProjectTesterAssignment,
  ProjectWorkspaceStatus,
  Sprint,
  SprintProgress,
  SprintStatus,
  WorkflowTaskStatus,
  WorkspaceProject,
  WorkspaceRole,
  WorkspaceTask,
  WorkspaceTaskFilters,
  TaskHistory,
  TestCase,
  TestCaseTaskOption,
  TestExecution,
  BugReport,
  BuildRecord,
} from './workspace.models';

export interface User {
  id: string;
  fullName: string;
  email: string;
  role: string;
  status: string;
  skills: string[];
  createdAt: string;
}

export interface Project {
  id: string;
  name: string;
  description: string;
  startDate: string;
  deadline: string;
  status: string;
  progress: number;
  managerName?: string;
  acknowledged?: boolean;
  repositoryUrl?: string;
  ciProvisioningStatus?: 'NOT_CONFIGURED' | 'PENDING' | 'CONFIGURED' | 'FAILED';
  ciProvisioningError?: string | null;
}

export interface ProjectTask {
  id: string;
  title: string;
  description: string;
  priority: TaskPriority;
  status: TaskStatus;
  deadline: string;
  projectName: string;
  assigneeName?: string;
  storyPoints: number;
}

export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL' | 'URGENT';
export type TaskStatus = 'ASSIGNED' | 'ACCEPTED' | 'REJECTED' | 'IN_PROGRESS' | 'COMPLETED';

export interface NotificationItem {
  id: string;
  title: string;
  message: string;
  actorName?: string;
  actorId?: string | null;
  taskId?: string | null;
  taskTitle?: string | null;
  sprintId?: string | null;
  sprintName?: string | null;
  eventType?: string;
  createdAt: string;
  read: boolean;
}

export interface DeliveryRecord {
  id: string;
  kind: 'STAGE' | 'DEPLOYMENT' | 'RELEASE' | 'ROLLBACK';
  status: 'PENDING' | 'RUNNING' | 'SUCCESS' | 'FAILURE' | 'SKIPPED' | 'REQUESTED';
  projectId: string;
  repository: string;
  runId: number | null;
  stageName: string | null;
  version: string | null;
  environment: string | null;
  sourceCommit: string | null;
  releaseNotes: string | null;
  targetRecordId: string | null;
  renderDeployId: string | null;
  message: string | null;
  createdAt: string;
  completedAt: string | null;
}

export interface SonarQualityProject {
  projectId: string;
  projectName: string;
  repositoryUrl: string | null;
  projectKey: string | null;
  connected: boolean;
  available: boolean;
  message: string | null;
  qualityGate: string | null;
  bugs: number | null;
  vulnerabilities: number | null;
  codeSmells: number | null;
  coverage: number | null;
  duplicatedLinesDensity: number | null;
  linesOfCode: number | null;
  lastAnalysisDate: string | null;
}

export interface MonitoringOverview { configured: boolean; message?: string; metrics?: Record<string, string | number | null>; }
export interface MonitoringAlerts { configured: boolean; firingCount?: number | string; pendingCount?: number | string; }

export interface LoginResponse {
  token: string;
  user: User;
}

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly session = inject(AuthSessionService);
  private readonly baseUrl = 'https://neuro-forge-nexus.onrender.com/api';
  private readonly pageSize = 100;

  hasToken(): boolean {
    return this.session.hasToken();
  }

  setToken(token: string): void {
    this.session.setToken(token);
  }

  clearToken(): void {
    this.session.clear();
  }

  getToken(): string | null {
    return this.session.getToken();
  }

  register(request: {
    fullName: string;
    email: string;
    password: string;
    role: string;
    skills: string[];
  }): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/auth/register`, request);
  }

  login(request: { email: string; password: string }): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${this.baseUrl}/auth/login`, request);
  }

  me(): Observable<User> {
    return this.http.get<User>(`${this.baseUrl}/me`);
  }

  users(): Observable<User[]> {
    return this.http.get<User[]>(`${this.baseUrl}/admin/users`);
  }

  updateUserStatus(userId: string, status: 'APPROVED' | 'REJECTED' | 'SUSPENDED'): Observable<void> {
    return this.http.patch<void>(`${this.baseUrl}/admin/users/${encodeURIComponent(userId)}/status`, { status });
  }

  updateUserRole(userId: string, role: Exclude<WorkspaceRole, 'ADMIN'>): Observable<void> {
    return this.http.patch<void>(`${this.baseUrl}/admin/users/${encodeURIComponent(userId)}/role`, { role });
  }

  developers(): Observable<User[]> {
    return this.http.get<User[]>(`${this.baseUrl}/developers`);
  }

  testers(): Observable<User[]> {
    return this.http.get<User[]>(`${this.baseUrl}/testers`);
  }

  devOpsEngineers(): Observable<User[]> {
    return this.http.get<User[]>(`${this.baseUrl}/devops-engineers`);
  }

  projects(): Observable<WorkspaceProject[]> {
    return this.http.get<WorkspaceProject[]>(`${this.baseUrl}/projects`);
  }

  project(projectId: string): Observable<WorkspaceProject> {
    return this.http.get<WorkspaceProject>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}`);
  }

  createProject(request: {
    name: string;
    description: string;
    startDate: string;
    deadline: string;
    managerId: string;
    repositoryUrl: string;
  }): Observable<WorkspaceProject> {
    return this.http.post<WorkspaceProject>(`${this.baseUrl}/projects`, request);
  }

  updateProject(projectId: string, request: {
    name: string;
    description: string;
    startDate: string;
    expectedEndDate: string;
    repositoryUrl: string | null;
  }): Observable<WorkspaceProject> {
    return this.http.put<WorkspaceProject>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}`, request);
  }

  deleteProject(projectId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}`);
  }

  retryProjectCiProvisioning(projectId: string): Observable<WorkspaceProject> {
    return this.http.post<WorkspaceProject>(
      `${this.baseUrl}/projects/${encodeURIComponent(projectId)}/ci/provision`, {},
    );
  }

  updateProjectStatus(projectId: string, status: ProjectWorkspaceStatus): Observable<WorkspaceProject> {
    return this.http.patch<WorkspaceProject>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}/status`, { status });
  }

  acknowledgeProject(projectId: string): Observable<WorkspaceProject> {
    return this.http.patch<WorkspaceProject>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}/acknowledge`, {});
  }

  respondToProject(projectId: string, decision: 'ACCEPTED' | 'DECLINED'): Observable<WorkspaceProject> {
    return this.http.patch<WorkspaceProject>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}/assignment-response`, { decision });
  }

  assignProjectManager(projectId: string, managerId: string): Observable<WorkspaceProject> {
    return this.http.put<WorkspaceProject>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}/manager`, { managerId });
  }

  projectMembers(projectId: string): Observable<ProjectMember[]> {
    return this.http.get<ProjectMember[]>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}/members`);
  }

  projectDevOpsAssignees(projectId: string): Observable<ProjectDevOpsAssignment[]> {
    return this.http.get<ProjectDevOpsAssignment[]>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}/devops-assignees`);
  }

  assignProjectDevOpsEngineer(projectId: string, userId: string): Observable<ProjectDevOpsAssignment> {
    return this.http.post<ProjectDevOpsAssignment>(
      `${this.baseUrl}/projects/${encodeURIComponent(projectId)}/devops-assignees`, { userId },
    );
  }

  removeProjectDevOpsEngineer(projectId: string, userId: string): Observable<void> {
    return this.http.delete<void>(
      `${this.baseUrl}/projects/${encodeURIComponent(projectId)}/devops-assignees/${encodeURIComponent(userId)}`,
    );
  }

  projectTesterAssignees(projectId: string): Observable<ProjectTesterAssignment[]> {
    return this.http.get<ProjectTesterAssignment[]>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}/tester-assignees`);
  }

  assignProjectTester(projectId: string, userId: string): Observable<ProjectTesterAssignment> {
    return this.http.post<ProjectTesterAssignment>(
      `${this.baseUrl}/projects/${encodeURIComponent(projectId)}/tester-assignees`, { userId },
    );
  }

  removeProjectTester(projectId: string, userId: string): Observable<void> {
    return this.http.delete<void>(
      `${this.baseUrl}/projects/${encodeURIComponent(projectId)}/tester-assignees/${encodeURIComponent(userId)}`,
    );
  }

  addProjectMember(projectId: string, userId: string): Observable<ProjectMember> {
    return this.http.post<ProjectMember>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}/members`, { userId });
  }

  removeProjectMember(projectId: string, userId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}/members/${encodeURIComponent(userId)}`);
  }

  projectAssignmentHistory(projectId: string): Observable<ProjectAssignmentHistory[]> {
    return this.http.get<ProjectAssignmentHistory[]>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}/assignment-history`);
  }

  testCaseTasks(projectId: string): Observable<TestCaseTaskOption[]> {
    return this.http.get<TestCaseTaskOption[]>(`${this.baseUrl}/test-cases/tasks`, { params: new HttpParams().set('projectId', projectId) });
  }

  testCases(projectId: string): Observable<TestCase[]> {
    return this.http.get<TestCase[]>(`${this.baseUrl}/test-cases`, { params: new HttpParams().set('projectId', projectId) });
  }

  createTestCase(request: { projectId: string; taskId: string; title: string; description: string; preconditions: string; testSteps: string; expectedResult: string; priority: string }): Observable<TestCase> {
    return this.http.post<TestCase>(`${this.baseUrl}/test-cases`, request);
  }

  updateTestCase(testCaseId: string, request: { projectId: string; taskId: string; title: string; description: string; preconditions: string; testSteps: string; expectedResult: string; priority: string }): Observable<TestCase> {
    return this.http.put<TestCase>(`${this.baseUrl}/test-cases/${encodeURIComponent(testCaseId)}`, request);
  }

  archiveTestCase(testCaseId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/test-cases/${encodeURIComponent(testCaseId)}`);
  }

  testExecutions(testCaseId: string): Observable<TestExecution[]> {
    return this.http.get<TestExecution[]>(`${this.baseUrl}/test-executions`, { params: new HttpParams().set('testCaseId', testCaseId) });
  }

  createTestExecution(request: { testCaseId: string; status: string; actualResult: string; notes: string }): Observable<TestExecution> {
    return this.http.post<TestExecution>(`${this.baseUrl}/test-executions`, request);
  }

  sonarQuality(): Observable<SonarQualityProject[]> {
    return this.http.get<SonarQualityProject[]>(`${this.baseUrl}/quality/sonar`);
  }

  builds(): Observable<BuildRecord[]> {
    return this.http.get<BuildRecord[]>(`${this.baseUrl}/cicd/builds`);
  }

  monitoringOverview(): Observable<MonitoringOverview> {
    return this.http.get<MonitoringOverview>(`${this.baseUrl}/monitoring/overview`);
  }

  monitoringAlerts(): Observable<MonitoringAlerts> {
    return this.http.get<MonitoringAlerts>(`${this.baseUrl}/monitoring/alerts`);
  }

  backendHealth(): Observable<{ status: string }> {
    const backendUrl = this.baseUrl.replace(/\/api$/, '');
    return this.http.get<{ status: string }>(`${backendUrl}/actuator/health`);
  }

  deliveryRecords(projectId?: string): Observable<DeliveryRecord[]> {
    const params = projectId ? new HttpParams().set('projectId', projectId) : undefined;
    return this.http.get<DeliveryRecord[]>(`${this.baseUrl}/cicd/delivery`, { params });
  }

  deployProject(projectId: string): Observable<DeliveryRecord> {
    return this.http.post<DeliveryRecord>(`${this.baseUrl}/cicd/delivery/projects/${encodeURIComponent(projectId)}/deploy`, {});
  }

  createRelease(request: { projectId: string; version: string; releaseNotes: string }): Observable<DeliveryRecord> {
    return this.http.post<DeliveryRecord>(`${this.baseUrl}/cicd/delivery/releases`, request);
  }

  requestRollback(releaseId: string): Observable<DeliveryRecord> {
    return this.http.post<DeliveryRecord>(`${this.baseUrl}/cicd/delivery/releases/${encodeURIComponent(releaseId)}/rollback`, {});
  }

  bugReports(projectId: string): Observable<BugReport[]> {
    return this.http.get<BugReport[]>(`${this.baseUrl}/bug-reports`, { params: new HttpParams().set('projectId', projectId) });
  }

  createBugReport(request: { testCaseId: string; executionId: string; title: string; description: string; severity: string }): Observable<BugReport> {
    return this.http.post<BugReport>(`${this.baseUrl}/bug-reports`, request);
  }

  updateBugReportStatus(bugId: string, status: string): Observable<BugReport> {
    return this.http.patch<BugReport>(`${this.baseUrl}/bug-reports/${encodeURIComponent(bugId)}/status`, { status });
  }
  tasks(): Observable<ProjectTask[]> {
    return this.http.get<ProjectTask[]>(`${this.baseUrl}/tasks`);
  }

  createTask(request: {
    projectId: string;
    title: string;
    description: string;
    assigneeId: string;
    priority: string;
    deadline: string;
    startDate?: string;
    storyPoints: number;
  }): Observable<ProjectTask> {
    return this.http.post<ProjectTask>(`${this.baseUrl}/tasks`, request);
  }

  workspaceTasks(filters: WorkspaceTaskFilters = {}): Observable<WorkspaceTask[]> {
    const listPage = (page: number): Observable<Page<WorkspaceTask>> => {
      let params = new HttpParams().set('page', page).set('size', this.pageSize);
      for (const [key, value] of Object.entries(filters)) {
        if (value) params = params.set(key, value);
      }
      return this.http.get<Page<WorkspaceTask>>(`${this.baseUrl}/tasks`, { params });
    };
    return listPage(0).pipe(
      expand((result) => result.number + 1 < result.totalPages ? listPage(result.number + 1) : EMPTY),
      map((result) => result.content),
      reduce((all, tasks) => all.concat(tasks), [] as WorkspaceTask[]),
    );
  }

  workspaceTask(taskId: string): Observable<WorkspaceTask> {
    return this.http.get<WorkspaceTask>(`${this.baseUrl}/tasks/${encodeURIComponent(taskId)}`);
  }

  updateWorkspaceTask(taskId: string, request: {
    title: string;
    description: string;
    priority: TaskPriority;
    startDate: string;
    dueDate: string;
    storyPoints: number;
  }): Observable<WorkspaceTask> {
    return this.http.put<WorkspaceTask>(`${this.baseUrl}/tasks/${encodeURIComponent(taskId)}`, request);
  }

  reassignTask(taskId: string, assigneeId: string): Observable<WorkspaceTask> {
    return this.http.put<WorkspaceTask>(`${this.baseUrl}/tasks/${encodeURIComponent(taskId)}/assignee`, { assigneeId });
  }

  respondToWorkspaceTask(taskId: string, decision: 'ACCEPTED' | 'DECLINED'): Observable<WorkspaceTask> {
    return this.http.post<WorkspaceTask>(`${this.baseUrl}/tasks/${encodeURIComponent(taskId)}/assignment-response`, { decision });
  }

  changeTaskStatus(taskId: string, status: WorkflowTaskStatus): Observable<WorkspaceTask> {
    return this.http.patch<WorkspaceTask>(`${this.baseUrl}/tasks/${encodeURIComponent(taskId)}/status`, { status });
  }

  archiveTask(taskId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/tasks/${encodeURIComponent(taskId)}`);
  }

  taskHistory(taskId: string): Observable<TaskHistory[]> {
    return this.http.get<TaskHistory[]>(`${this.baseUrl}/tasks/${encodeURIComponent(taskId)}/history`);
  }

  sprints(projectId?: string): Observable<Sprint[]> {
    const listPage = (page: number): Observable<Page<Sprint>> => {
      let params = new HttpParams().set('page', page).set('size', this.pageSize);
      if (projectId) params = params.set('projectId', projectId);
      return this.http.get<Page<Sprint>>(`${this.baseUrl}/sprints`, { params });
    };
    return listPage(0).pipe(
      expand((result) => result.number + 1 < result.totalPages ? listPage(result.number + 1) : EMPTY),
      map((result) => result.content),
      reduce((all, items) => all.concat(items), [] as Sprint[]),
    );
  }

  sprint(sprintId: string): Observable<Sprint> {
    return this.http.get<Sprint>(`${this.baseUrl}/sprints/${encodeURIComponent(sprintId)}`);
  }

  createSprint(request: {
    projectId: string;
    name: string;
    goal: string;
    description: string;
    startDate: string;
    endDate: string;
  }): Observable<Sprint> {
    return this.http.post<Sprint>(`${this.baseUrl}/sprints`, request);
  }

  updateSprint(sprintId: string, request: {
    name: string;
    goal: string;
    description: string;
    startDate: string;
    endDate: string;
  }): Observable<Sprint> {
    return this.http.put<Sprint>(`${this.baseUrl}/sprints/${encodeURIComponent(sprintId)}`, request);
  }

  updateSprintStatus(sprintId: string, status: SprintStatus): Observable<Sprint> {
    return this.http.patch<Sprint>(`${this.baseUrl}/sprints/${encodeURIComponent(sprintId)}/status`, { status });
  }

  archiveSprint(sprintId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/sprints/${encodeURIComponent(sprintId)}`);
  }

  sprintProgress(sprintId: string): Observable<SprintProgress> {
    return this.http.get<SprintProgress>(`${this.baseUrl}/sprints/${encodeURIComponent(sprintId)}/progress`);
  }

  sprintTasks(sprintId: string): Observable<WorkspaceTask[]> {
    const listPage = (page: number): Observable<Page<WorkspaceTask>> => this.http.get<Page<WorkspaceTask>>(
      `${this.baseUrl}/sprints/${encodeURIComponent(sprintId)}/tasks`,
      { params: new HttpParams().set('page', page).set('size', this.pageSize) },
    );
    return listPage(0).pipe(
      expand((result) => result.number + 1 < result.totalPages ? listPage(result.number + 1) : EMPTY),
      map((result) => result.content),
      reduce((all, tasks) => all.concat(tasks), [] as WorkspaceTask[]),
    );
  }

  addTaskToSprint(sprintId: string, taskId: string): Observable<Sprint> {
    return this.http.post<Sprint>(`${this.baseUrl}/sprints/${encodeURIComponent(sprintId)}/tasks`, { taskId });
  }

  removeTaskFromSprint(sprintId: string, taskId: string): Observable<Sprint> {
    return this.http.delete<Sprint>(`${this.baseUrl}/sprints/${encodeURIComponent(sprintId)}/tasks/${encodeURIComponent(taskId)}`);
  }

  respondToTask(taskId: string, status: 'ACCEPTED' | 'REJECTED'): Observable<ProjectTask> {
    return this.http.patch<ProjectTask>(`${this.baseUrl}/tasks/${encodeURIComponent(taskId)}/response`, { status });
  }

  notifications(): Observable<NotificationItem[]> {
    return this.http.get<NotificationItem[]>(`${this.baseUrl}/notifications`);
  }

  markNotificationRead(notificationId: string): Observable<void> {
    return this.http.patch<void>(`${this.baseUrl}/notifications/${encodeURIComponent(notificationId)}/read`, {});
  }

  markAllNotificationsRead(): Observable<void> {
    return this.http.patch<void>(`${this.baseUrl}/notifications/read-all`, {});
  }
}
