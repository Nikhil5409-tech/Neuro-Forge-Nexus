import { ChangeDetectorRef, Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { catchError, forkJoin, Observable, of } from 'rxjs';
import { ApiService, DeliveryRecord, LoginResponse, NotificationItem, ProjectTask, TaskPriority, SonarQualityProject, User } from './api.service';
import {
  ProjectAssignmentHistory,
  ProjectMember,
  ProjectDevOpsAssignment,
  ProjectTesterAssignment,
  ProjectWorkspaceStatus,
  Sprint,
  SprintProgress,
  SprintStatus,
  TaskHistory,
  WorkflowTaskStatus,
  WorkspaceProject,
  WorkspaceRole,
  WorkspaceTask,
  TestCase,
  TestCasePriority,
  TestCaseTaskOption,
  TestExecution,
  TestExecutionStatus,
  BugReport,
  BugReportSeverity,
  BugReportStatus,
  BuildRecord,
} from './workspace.models';
import { allowedNextStatuses, canTransitionTask, groupTasksByStatus } from './task-board';

type Role = WorkspaceRole;
type Stat = { label: string; value: number | string; icon: string; color: string; trend: string };

@Component({
  imports: [FormsModule],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App implements OnInit {
  private readonly api = inject(ApiService);
  private readonly changeDetector = inject(ChangeDetectorRef);

  authenticated = false;
  registering = false;
  busy = false;
  menuOpen = false;
  activeView = 'Overview';
  authError = '';
  authSuccess = '';
  loadError = '';
  modalError = '';
  notice = '';
  currentUser: User | null = null;
  users: User[] = [];
  pendingUsers: User[] = [];
  developers: User[] = [];
  managers: User[] = [];
  devopsEngineers: User[] = [];
  testers: User[] = [];
  projects: WorkspaceProject[] = [];
  tasks: ProjectTask[] = [];
  workspaceTasks: WorkspaceTask[] = [];
  sprints: Sprint[] = [];
  notifications: NotificationItem[] = [];
  projectMembers: Record<string, ProjectMember[]> = {};
  projectDevOpsAssignments: Record<string, ProjectDevOpsAssignment[]> = {};
  projectTesterAssignments: Record<string, ProjectTesterAssignment[]> = {};
  projectHistory: ProjectAssignmentHistory[] = [];
  taskHistory: TaskHistory[] = [];
  testCases: TestCase[] = [];
  testCaseTasks: TestCaseTaskOption[] = [];
  executionsByCase: Record<string, TestExecution[]> = {};
  executionHistoryLoading: Record<string, boolean> = {};
  executingTestCaseId = '';
  savingExecution = false;
  executionData = { status: 'PASS' as TestExecutionStatus, actualResult: '', notes: '' };
  failedTestCaseId = '';
  failedExecutionId = '';
  showBugForm = false;
  bugData = { title: '', description: '', severity: 'MEDIUM' as BugReportSeverity };
  bugReports: BugReport[] = [];
  builds: BuildRecord[] = [];
  deliveryRecords: DeliveryRecord[] = [];
  backendHealthStatus = 'UNKNOWN';
  backendHealthLoading = false;
  backendHealthError = '';
  backendHealthCheckedAt: Date | null = null;
  monitoringOverview: import('./api.service').MonitoringOverview | null = null;
  monitoringAlerts: import('./api.service').MonitoringAlerts | null = null;
  monitoringMetricsLoading = false;
  monitoringMetricsError = '';
  deliveryLoadError = '';
  deliveryLoading = false;
  deliveryVersion = '';
  deliveryNotes = '';
  buildLoadError = '';
  sonarQualityProjects: SonarQualityProject[] = [];
  sonarQualityLoadError = '';
  sonarQualityLoading = false;
  selectedQualityProjectId = '';
  selectedBuildProjectId = '';
  selectedBugProjectId = '';
  selectedTestCaseProjectId = '';
  showTestCaseForm = false;
  editingTestCaseId = '';
  testCaseData = { taskId: '', title: '', description: '', preconditions: '', testSteps: '', expectedResult: '', priority: 'MEDIUM' as TestCasePriority };
  historyTaskTitle = '';
  historyProjectName = '';
  selectedSprintId = '';
  activeSprintProgress: SprintProgress | null = null;
  activeSprintTasks: WorkspaceTask[] = [];
  projectQuery = '';
  userQuery = '';
  developerQuery = '';
  kanbanProjectId = '';
  kanbanSearch = '';
  showProjectForm = false;
  showTaskForm = false;
  showSprintForm = false;
  showTaskHistory = false;
  showProjectHistory = false;
  editingProjectId = '';
  editingTaskId = '';
  editingSprintId = '';
  projectMemberId = '';
  projectRemoveMemberId = '';
  projectDevOpsEngineerId = '';
  projectTesterId = '';
  sprintTaskId = '';
  selectedProjectId = '';
  editingUserRoleId = '';

  authData = { fullName: '', email: '', password: '', role: 'DEVELOPER' as Exclude<Role, 'ADMIN'>, skills: '' };
  projectData = { name: '', description: '', startDate: '', deadline: '', managerId: '', repositoryUrl: '' };
  taskData = { projectId: '', title: '', description: '', assigneeId: '', priority: 'MEDIUM' as TaskPriority, storyPoints: 1, startDate: '', deadline: '' };
  sprintData = { projectId: '', name: '', goal: '', description: '', startDate: '', endDate: '' };
  readonly allRoles: Exclude<Role, 'ADMIN'>[] = ['PROJECT_MANAGER', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER'];

  readonly navigation = [
    { label: 'Overview', icon: '◫', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER'] },
    { label: 'Projects', icon: '▦', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER'] },
    { label: 'Test cases', icon: '✓', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER', 'TESTER'] },
    { label: 'Bug reports', icon: '⚑', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER', 'TESTER'] },
    { label: 'Approvals', icon: '✓', roles: ['ADMIN'] },
    { label: 'Users', icon: '♙', roles: ['ADMIN'] },
    { label: 'Team', icon: '♧', roles: ['ADMIN', 'PROJECT_MANAGER'] },
    { label: 'Tasks', icon: '☷', roles: ['ADMIN', 'PROJECT_MANAGER'] },
    { label: 'Kanban', icon: '▤', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER'] },
    { label: 'My tasks', icon: '↗', roles: ['DEVELOPER'] },
    { label: 'Sprints', icon: '◷', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER'] },
    { label: 'Build status', icon: '⚙', roles: ['ADMIN', 'DEVOPS_ENGINEER'] },
    { label: 'Monitoring', icon: '◉', roles: ['ADMIN', 'DEVOPS_ENGINEER'] },
    { label: 'Code quality', icon: '◈', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER'] },
    { label: 'Delivery', icon: '⇧', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER'] },
    { label: 'Notifications', icon: '♧', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER'] },
  ];

  readonly deliverySections = ['Repositories', 'Build status', 'Deployments', 'CI/CD pipelines', 'Monitoring'];
  readonly monitoringScreens = ['Service Health', 'Resource Monitoring', 'Deployment Tracking', 'Alert Management', 'Log Analysis', 'Rollback Validation'];
  selectedMonitoringScreen = 'Service Health';
  readonly testingSections = ['Test plans', 'Execution history', 'Quality insights'];

  get firstName(): string {
    return this.currentUser?.fullName.split(' ')[0] ?? 'there';
  }

  get greeting(): string {
    const hour = new Date().getHours();
    return hour < 12 ? 'Good morning' : hour < 18 ? 'Good afternoon' : 'Good evening';
  }

  get todayLabel(): string {
    return new Intl.DateTimeFormat('en', { weekday: 'short', month: 'short', day: 'numeric' }).format(new Date());
  }

  get canCreateProject(): boolean {
    return this.currentUser?.role === 'ADMIN';
  }

  get canAssignTasks(): boolean {
    return this.currentUser?.role === 'PROJECT_MANAGER' && this.projects.some((project) => project.acknowledged || project.assignmentStatus === 'ACCEPTED');
  }

  get canCreateWorkspaceTask(): boolean {
    return this.canAssignTasks;
  }

  get assignableProjects(): WorkspaceProject[] {
    return this.projects.filter((project) => project.acknowledged || project.assignmentStatus === 'ACCEPTED');
  }

  get canReadWorkspaceTasks(): boolean {
    return ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER'].includes(this.currentUser?.role ?? '');
  }

  get canReadSprints(): boolean {
    return this.canReadWorkspaceTasks;
  }

  get isAdmin(): boolean {
    return this.currentUser?.role === 'ADMIN';
  }

  get isManager(): boolean {
    return this.currentUser?.role === 'PROJECT_MANAGER';
  }

  get pendingCount(): number {
    return this.pendingUsers.length;
  }

  get unreadCount(): number {
    return this.notifications.filter((item) => !item.read).length;
  }

  get unreadProjectCount(): number {
    return this.notifications.filter((item) => !item.read && item.eventType?.startsWith('PROJECT_')).length;
  }

  get unreadTaskCount(): number {
    return this.notifications.filter((item) => !item.read && item.taskId != null).length;
  }

  get unreadTeamCount(): number {
    return this.unreadProjectCount;
  }

  get selectedProjectBuildGroup(): { project: WorkspaceProject; builds: BuildRecord[]; latest: BuildRecord | null } | undefined {
    return this.projectBuildGroups.find((group) => group.project.id === this.selectedBuildProjectId);
  }

  get selectedProjectBuilds(): BuildRecord[] {
    return this.selectedProjectBuildGroup?.builds ?? [];
  }

  get buildSuccessCount(): number {
    return this.selectedProjectBuilds.filter((build) => build.status === 'SUCCESS').length;
  }

  get buildFailureCount(): number {
    return this.selectedProjectBuilds.filter((build) => build.status === 'FAILURE').length;
  }

  get buildRunningCount(): number {
    return this.selectedProjectBuilds.filter((build) => build.status === 'RUNNING').length;
  }

  get buildCancelledCount(): number {
    return this.selectedProjectBuilds.filter((build) => build.status === 'CANCELLED').length;
  }

  get buildSuccessRate(): number {
    return this.selectedProjectBuilds.length ? Math.round((this.buildSuccessCount / this.selectedProjectBuilds.length) * 100) : 0;
  }

  get buildFailureRate(): number {
    return this.selectedProjectBuilds.length ? Math.round((this.buildFailureCount / this.selectedProjectBuilds.length) * 100) : 0;
  }

  get buildRunningRate(): number {
    return this.selectedProjectBuilds.length ? Math.round((this.buildRunningCount / this.selectedProjectBuilds.length) * 100) : 0;
  }

  get selectedTaskProject(): WorkspaceProject | undefined {
    return this.projects.find((project) => project.id === this.taskData.projectId);
  }

  get selectedTaskDevelopers(): User[] {
    const assignedIds = new Set((this.projectMembers[this.taskData.projectId] ?? []).map((member) => member.userId));
    return this.developers.filter((developer) => assignedIds.has(developer.id));
  }

  onTaskProjectChange(projectId: string): void {
    this.taskData.projectId = projectId;
    this.taskData.assigneeId = '';
    if (projectId) this.loadProjectMembers(projectId);
  }

  get taskBoardColumns() {
    return groupTasksByStatus(this.kanbanTasks);
  }

  get kanbanTasks(): WorkspaceTask[] {
    const query = this.kanbanSearch.trim().toLowerCase();
    return this.workspaceTasks.filter((task) =>
      (!this.kanbanProjectId || task.projectId === this.kanbanProjectId)
      && (!query || `${task.title} ${task.description} ${task.projectName} ${task.assigneeName}`.toLowerCase().includes(query)));
  }

  get selectedSprint(): Sprint | undefined {
    return this.sprints.find((sprint) => sprint.id === this.selectedSprintId);
  }

  get sprintProgress(): SprintProgress | Sprint | null {
    return this.activeSprintProgress ?? this.selectedSprint ?? null;
  }

  get knownDevelopers(): Array<{ id: string; fullName: string; skills: string[] }> {
    const known = new Map<string, { id: string; fullName: string; skills: string[] }>();
    for (const developer of this.developers) {
      known.set(developer.id, { id: developer.id, fullName: developer.fullName, skills: developer.skills });
    }
    for (const task of this.workspaceTasks) {
      if (!known.has(task.assigneeId)) {
        known.set(task.assigneeId, { id: task.assigneeId, fullName: task.assigneeName, skills: [] });
      }
    }
    return [...known.values()].sort((first, second) => first.fullName.localeCompare(second.fullName));
  }

  get selectableSprintTasks(): WorkspaceTask[] {
    return this.workspaceTasks.filter((task) => task.projectId === this.selectedSprint?.projectId && !task.sprintId);
  }

  get overviewTitle(): string {
    switch (this.currentUser?.role) {
      case 'ADMIN': return 'Here’s your workspace.';
      case 'PROJECT_MANAGER': return 'Let’s move work forward.';
      case 'DEVELOPER': return 'Ready for your next build?';
      case 'TESTER': return 'Quality starts here.';
      case 'DEVOPS_ENGINEER': return 'Your delivery pulse.';
      default: return 'Your workspace.';
    }
  }

  get overviewSubtitle(): string {
    switch (this.currentUser?.role) {
      case 'ADMIN': return 'A clear view of your people, projects and progress.';
      case 'PROJECT_MANAGER': return 'A little clarity for everything you’re coordinating.';
      case 'DEVELOPER': return 'Your assignments and team updates, all in one place.';
      case 'TESTER': return 'Your workspace is ready. Testing tools are on the roadmap.';
      case 'DEVOPS_ENGINEER': return 'Track builds, follow project delivery workflows and monitor the health of your assigned repositories.';
      default: return 'A calm, connected view of your work.';
    }
  }

  get stats(): Stat[] {
    const role = this.currentUser?.role;
    if (role === 'ADMIN') {
      return [
        { label: 'Registered users', value: this.users.length, icon: '♙', color: 'stat-violet', trend: 'Workspace' },
        { label: 'Active projects', value: this.projects.filter((project) => this.projectStatus(project) !== 'COMPLETED').length, icon: '◫', color: 'stat-blue', trend: 'In progress' },
        { label: 'Pending approvals', value: this.pendingUsers.length, icon: '◷', color: 'stat-amber', trend: this.pendingUsers.length ? 'Needs review' : 'All caught up' },
        { label: 'Tasks in motion', value: this.tasks.filter((task) => ['ACCEPTED', 'IN_PROGRESS'].includes(task.status)).length, icon: '↗', color: 'stat-green', trend: 'Across projects' },
      ];
    }
    if (role === 'PROJECT_MANAGER') {
      return [
        { label: 'My projects', value: this.projects.length, icon: '◫', color: 'stat-violet', trend: 'Assigned to you' },
        { label: 'Open tasks', value: this.tasks.filter((task) => !['COMPLETED', 'REJECTED'].includes(task.status)).length, icon: '☷', color: 'stat-blue', trend: 'Across projects' },
        { label: 'Awaiting response', value: this.tasks.filter((task) => task.status === 'ASSIGNED').length, icon: '◷', color: 'stat-amber', trend: 'From your team' },
        { label: 'Team developers', value: this.developers.length, icon: '♧', color: 'stat-green', trend: 'Available teammates' },
      ];
    }
    return [
      { label: 'My projects', value: this.projects.length, icon: '◫', color: 'stat-violet', trend: 'You’re part of' },
      { label: role === 'DEVELOPER' ? 'My assignments' : 'Team tasks', value: this.currentUser?.role === 'DEVELOPER' ? this.tasks.length : this.tasks.length, icon: '☷', color: 'stat-blue', trend: role === 'DEVELOPER' ? 'Assigned to you' : 'Across projects' },
      { label: 'Notifications', value: this.unreadCount, icon: '♧', color: 'stat-amber', trend: 'Unread updates' },
      { label: 'Workspace status', value: 'Active', icon: '✓', color: 'stat-green', trend: 'You’re all set' },
    ];
  }

  get filteredProjects(): WorkspaceProject[] {
    const query = this.projectQuery.trim().toLowerCase();
    return this.projects.filter((project) => `${project.name} ${project.description} ${project.managerName ?? ''}`.toLowerCase().includes(query));
  }

  get filteredPendingUsers(): User[] {
    const query = this.userQuery.trim().toLowerCase();
    return this.pendingUsers.filter((user) => `${user.fullName} ${user.email} ${user.role} ${user.skills.join(' ')}`.toLowerCase().includes(query));
  }

  get filteredUsers(): User[] {
    const query = this.userQuery.trim().toLowerCase();
    return this.users.filter((user) => `${user.fullName} ${user.email} ${user.role} ${user.status}`.toLowerCase().includes(query));
  }

  get filteredDevelopers(): User[] {
    const query = this.developerQuery.trim().toLowerCase();
    return this.developers.filter((user) => `${user.fullName} ${user.skills.join(' ')}`.toLowerCase().includes(query));
  }

  ngOnInit(): void {
    if (this.api.hasToken()) {
      this.api.me().subscribe({
        next: (user) => {
          this.setSessionUser(user);
          this.loadWorkspace();
        },
        error: () => {
          this.api.clearToken();
          this.changeDetector.markForCheck();
        },
      });
    }
  }

  toggleAuthMode(): void {
    this.registering = !this.registering;
    this.authError = '';
    this.authSuccess = '';
  }

  submitAuth(): void {
    this.busy = true;
    this.authError = '';
    this.authSuccess = '';
    if (this.registering) {
      const request = {
        fullName: this.authData.fullName.trim(),
        email: this.authData.email.trim(),
        password: this.authData.password,
        role: this.authData.role,
        skills: this.authData.role === 'DEVELOPER'
          ? this.authData.skills.split(',').map((skill) => skill.trim()).filter(Boolean)
          : [],
      };
      this.api.register(request).subscribe({
        next: () => {
          this.busy = false;
          this.authSuccess = 'Your request is in. An admin will review your account before you can sign in.';
          this.registering = false;
          this.authData.password = '';
          this.changeDetector.markForCheck();
        },
        error: (error: unknown) => this.handleAuthError(error),
      });
      return;
    }
    this.api.login({ email: this.authData.email.trim(), password: this.authData.password }).subscribe({
      next: (response: LoginResponse) => {
        this.api.setToken(response.token);
        this.setSessionUser(response.user);
        this.authData.password = '';
        this.busy = false;
        this.changeDetector.markForCheck();
        this.loadWorkspace();
      },
      error: (error: unknown) => this.handleAuthError(error),
    });
  }

  navigate(view: string): void {
    this.activeView = view;
    this.menuOpen = false;
    this.notice = '';
    if (view === 'Test cases') {
      if (!this.selectedTestCaseProjectId || !this.projects.some((project) => project.id === this.selectedTestCaseProjectId)) this.selectedTestCaseProjectId = this.projects[0]?.id ?? '';
      if (this.selectedTestCaseProjectId) this.loadTestCases(this.selectedTestCaseProjectId);
    }
    if (view === 'Build status') this.loadBuilds();
    if (view === 'Delivery' || view === 'Monitoring') this.loadDelivery();
    if (view === 'Monitoring') { this.loadBuilds(); this.loadMonitoringMetrics(); this.loadBackendHealth(); }
    if (view === 'Code quality') this.loadSonarQuality();
    if (view === 'Team') this.loadTeamAssignments();
    if (view === 'Bug reports') {
      if (!this.selectedBugProjectId || !this.projects.some((project) => project.id === this.selectedBugProjectId)) this.selectedBugProjectId = this.projects[0]?.id ?? '';
      if (this.selectedBugProjectId) this.loadBugReports(this.selectedBugProjectId);
    }
  }

  refreshWorkspace(): void {
    this.loadWorkspace();
  }

  refreshBuilds(): void {
    this.loadBuilds();
  }

  refreshDelivery(): void {
    this.loadDelivery();
  }

  refreshMonitoring(): void {
    this.loadDelivery();
    this.loadBuilds();
    this.loadMonitoringMetrics();
    this.loadBackendHealth();
  }

  selectMonitoringScreen(screen: string): void {
    if (this.monitoringScreens.includes(screen)) this.selectedMonitoringScreen = screen;
    if (screen === 'Service Health') { this.loadBackendHealth(); this.loadMonitoringMetrics(); }
    if (screen === 'Resource Monitoring' || screen === 'Alert Management') this.loadMonitoringMetrics();
    if (screen === 'Deployment Tracking' || screen === 'Rollback Validation') this.loadDelivery();
  }

  get selectedProjectDelivery(): DeliveryRecord[] {
    return this.deliveryRecords.filter(record => !this.selectedBuildProjectId || record.projectId === this.selectedBuildProjectId);
  }

  get projectDeployments(): DeliveryRecord[] {
    return this.selectedProjectDelivery.filter(record => record.kind === 'DEPLOYMENT');
  }

  get projectReleases(): DeliveryRecord[] {
    return this.selectedProjectDelivery.filter(record => record.kind === 'RELEASE');
  }

  get projectStages(): DeliveryRecord[] {
    return this.selectedProjectDelivery.filter(record => record.kind === 'STAGE');
  }

  get monitoringBuilds(): BuildRecord[] {
    const repositories = new Set(this.projects.filter(project => !this.selectedBuildProjectId || project.id === this.selectedBuildProjectId)
      .map(project => this.normalizeRepository(project.repositoryUrl ?? '')).filter(Boolean));
    return this.builds.filter(build => repositories.has(this.normalizeRepository(build.repository)));
  }

  get monitoringBuildSuccessCount(): number {
    return this.monitoringBuilds.filter(build => build.status === 'SUCCESS').length;
  }

  get monitoringBuildSuccessRate(): number | null {
    return this.monitoringBuilds.length
      ? Math.round((this.monitoringBuildSuccessCount / this.monitoringBuilds.length) * 100)
      : null;
  }

  get monitoringDeploymentSuccessCount(): number {
    return this.projectDeployments.filter(record => record.status === 'SUCCESS').length;
  }

  get monitoringDeploymentSuccessRate(): number | null {
    return this.projectDeployments.length
      ? Math.round((this.monitoringDeploymentSuccessCount / this.projectDeployments.length) * 100)
      : null;
  }

  get monitoringReleaseCount30d(): number {
    const cutoff = Date.now() - 30 * 24 * 60 * 60 * 1000;
    return this.projectReleases.filter(record => new Date(record.createdAt).getTime() >= cutoff).length;
  }

  get monitoringRollbackRecords(): DeliveryRecord[] {
    return this.selectedProjectDelivery.filter(record => record.kind === 'ROLLBACK');
  }

  get monitoringRollbackCompletedCount(): number {
    return this.monitoringRollbackRecords.filter(record => record.status === 'SUCCESS').length;
  }

  get monitoringRollbackFailedCount(): number {
    return this.monitoringRollbackRecords.filter(record => record.status === 'FAILURE').length;
  }

  get monitoringConfiguredAlertRuleCount(): number {
    return 5;
  }

  get monitoringLatestBuild(): BuildRecord | null {
    return [...this.monitoringBuilds].sort((a, b) => new Date(b.startedAt).getTime() - new Date(a.startedAt).getTime())[0] ?? null;
  }

  get monitoringLatestDeployment(): DeliveryRecord | null {
    return [...this.projectDeployments].sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())[0] ?? null;
  }

  deploySelectedProject(): void {
    if (!this.selectedBuildProjectId || !this.isDeliveryOperator) return;
    if (!confirm('Deploy the latest successful CI build of this project to its configured Render service?')) return;
    this.deliveryLoading = true;
    this.deliveryLoadError = '';
    this.api.deployProject(this.selectedBuildProjectId).subscribe({
      next: (record) => {
        this.deliveryLoading = false;
        this.notice = 'Render deployment triggered: ' + (record.renderDeployId || record.status) + '. Refresh delivery to check its status.';
        this.loadDelivery();
      },
      error: (error: unknown) => {
        this.deliveryLoading = false;
        this.deliveryLoadError = this.errorMessage(error, 'Render deployment could not be started. Check Render configuration.');
        this.changeDetector.markForCheck();
      },
    });
  }

  createDeliveryRelease(): void {
    if (!this.selectedBuildProjectId || !this.deliveryVersion.trim() || !this.isDeliveryOperator) return;
    this.api.createRelease({
      projectId: this.selectedBuildProjectId,
      version: this.deliveryVersion.trim(),
      releaseNotes: this.deliveryNotes.trim(),
    }).subscribe({
      next: () => {
        this.deliveryVersion = '';
        this.deliveryNotes = '';
        this.notice = 'Release history updated from a successful deployment.';
        this.loadDelivery();
      },
      error: (error: unknown) => {
        this.deliveryLoadError = this.errorMessage(error, 'Release could not be recorded. A successful deployment of this version is required.');
        this.changeDetector.markForCheck();
      },
    });
  }

  requestDeliveryRollback(release: DeliveryRecord): void {
    if (!this.canRollbackDelivery || !confirm('Roll back the Render service to the deployment linked to release ' + (release.version ?? '') + '? This will trigger a real deployment rollback.')) return;
    this.api.requestRollback(release.id).subscribe({
      next: () => {
        this.notice = 'Render rollback triggered. Refresh delivery to follow the rollback deployment status.';
        this.loadDelivery();
      },
      error: (error: unknown) => {
        this.deliveryLoadError = this.errorMessage(error, 'Rollback request could not be recorded.');
        this.changeDetector.markForCheck();
      },
    });
  }

  get isDeliveryOperator(): boolean {
    return this.currentUser?.role === 'DEVELOPER';
  }

  get canRollbackDelivery(): boolean {
    return this.currentUser?.role === 'DEVELOPER';
  }

  private loadDelivery(): void {
    this.loadBackendHealth();
    this.deliveryLoading = true;
    this.deliveryLoadError = '';
    this.api.deliveryRecords().subscribe({
      next: records => {
        this.deliveryRecords = records;
        this.deliveryLoading = false;
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => {
        this.deliveryLoading = false;
        this.deliveryLoadError = this.errorMessage(error, 'Delivery history could not be loaded.');
        this.changeDetector.markForCheck();
      },
    });
  }

  private loadMonitoringMetrics(): void {
    this.monitoringMetricsLoading = true;
    this.monitoringMetricsError = '';
    this.api.monitoringOverview().subscribe({
      next: value => { this.monitoringOverview = value; this.monitoringMetricsLoading = false; this.changeDetector.markForCheck(); },
      error: () => { this.monitoringMetricsError = 'Grafana Cloud metrics could not be loaded. Check backend read-token configuration.'; this.monitoringMetricsLoading = false; this.changeDetector.markForCheck(); },
    });
    this.api.monitoringAlerts().subscribe({
      next: value => { this.monitoringAlerts = value; this.changeDetector.markForCheck(); },
      error: () => { this.monitoringAlerts = null; this.changeDetector.markForCheck(); },
    });
  }

  monitoringMetric(key: string, unit = ''): string {
    const value = this.monitoringOverview?.metrics?.[key];
    if (value === null || value === undefined || value === '') return '—';
    const numeric = Number(value);
    if (!Number.isFinite(numeric)) return String(value);
    if (key.toLowerCase().includes('bytes')) return (numeric / (1024 * 1024)).toFixed(1) + ' MB';
    if (key === 'processCpuUsage') return (numeric * 100).toFixed(1) + '%';
    if (key === 'httpAverageLatencySeconds') return (numeric * 1000).toFixed(0) + ' ms';
    return numeric.toFixed(2) + unit;
  }

  get monitoringFiringAlertCount(): number { return Number(this.monitoringAlerts?.firingCount ?? 0); }

  private loadBackendHealth(): void {
    this.backendHealthLoading = true;
    this.backendHealthError = '';
    this.api.backendHealth().subscribe({
      next: health => {
        this.backendHealthStatus = health.status || 'UNKNOWN';
        this.backendHealthCheckedAt = new Date();
        this.backendHealthLoading = false;
        this.changeDetector.markForCheck();
      },
      error: () => {
        this.backendHealthStatus = 'DOWN';
        this.backendHealthCheckedAt = new Date();
        this.backendHealthLoading = false;
        this.backendHealthError = 'Backend health endpoint could not be reached.';
        this.changeDetector.markForCheck();
      },
    });
  }

  onBuildProjectChange(projectId: string): void {
    this.selectedBuildProjectId = projectId;
  }

  get selectedSonarQuality(): SonarQualityProject | undefined {
    return this.sonarQualityProjects.find((project) => project.projectId === this.selectedQualityProjectId);
  }

  refreshSonarQuality(): void {
    this.loadSonarQuality();
  }

  private loadSonarQuality(): void {
    this.sonarQualityLoading = true;
    this.sonarQualityLoadError = '';
    this.api.sonarQuality().subscribe({
      next: (items) => {
        this.sonarQualityProjects = items;
        if (!items.some((item) => item.projectId === this.selectedQualityProjectId)) {
          this.selectedQualityProjectId = items[0]?.projectId ?? '';
        }
        this.sonarQualityLoading = false;
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => {
        this.sonarQualityLoading = false;
        this.sonarQualityLoadError = this.errorMessage(error, 'SonarCloud quality metrics could not be loaded.');
        this.changeDetector.markForCheck();
      },
    });
  }

  onQualityProjectChange(projectId: string): void {
    this.selectedQualityProjectId = projectId;
  }

  retryCiProvisioning(project: WorkspaceProject): void {
    if (!this.isAdmin || !project.repositoryUrl) return;
    this.api.retryProjectCiProvisioning(project.id).subscribe({
      next: (updated) => {
        this.projects = this.projects.map((item) => item.id === updated.id ? updated : item);
        this.notice = updated.ciProvisioningStatus === 'CONFIGURED'
          ? `CI workflow update requested for ${updated.name}. GitHub Actions will receive the managed workflow shortly.`
          : `CI setup status: ${updated.ciProvisioningStatus ?? 'PENDING'}.`;
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => {
        this.notice = this.errorMessage(error, 'CI setup retry failed.');
        this.changeDetector.markForCheck();
      },
    });
  }

  get projectBuildGroups(): { project: WorkspaceProject; builds: BuildRecord[]; latest: BuildRecord | null }[] {
    return this.projects
      .filter((project) => !!project.repositoryUrl?.trim())
      .map((project) => {
        const key = this.normalizeRepository(project.repositoryUrl ?? '');
        const builds = this.builds.filter((build) => this.normalizeRepository(build.repository) === key);
        return { project, builds, latest: builds[0] ?? null };
      });
  }

  private normalizeRepository(value: string): string {
    return value.trim()
      .replace(/^git@github\.com:/i, '')
      .replace(/^https?:\/\/(www\.)?github\.com\//i, '')
      .replace(/\.git$/i, '')
      .replace(/\/$/, '')
      .toLowerCase();
  }

  private loadBuilds(): void {
    this.buildLoadError = '';
    this.api.builds().subscribe({
      next: (builds) => {
        this.builds = builds;
        const availableProjectIds = this.projectBuildGroups.map((group) => group.project.id);
        if (!availableProjectIds.includes(this.selectedBuildProjectId)) {
          this.selectedBuildProjectId = availableProjectIds[0] ?? '';
        }
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => {
        this.buildLoadError = this.errorMessage(error, 'Build history could not be loaded.');
        this.changeDetector.markForCheck();
      },
    });
  }

  logout(): void {
    this.api.clearToken();
    this.authenticated = false;
    this.currentUser = null;
    this.users = [];
    this.projects = [];
    this.tasks = [];
    this.workspaceTasks = [];
    this.sprints = [];
    this.notifications = [];
    this.projectMembers = {};
    this.projectHistory = [];
    this.taskHistory = [];
    this.testCases = [];
    this.testCaseTasks = [];
    this.executionsByCase = {};
    this.executionHistoryLoading = {};
    this.executingTestCaseId = '';
    this.savingExecution = false;
    this.failedTestCaseId = '';
    this.failedExecutionId = '';
    this.bugReports = [];
    this.builds = [];
    this.deliveryRecords = [];
    this.deliveryLoadError = '';
    this.deliveryLoading = false;
    this.deliveryVersion = '';
    this.deliveryNotes = '';
    this.buildLoadError = '';
    this.sonarQualityProjects = [];
    this.sonarQualityLoadError = '';
    this.sonarQualityLoading = false;
    this.selectedQualityProjectId = '';
    this.selectedBugProjectId = '';
    this.showBugForm = false;
    this.selectedTestCaseProjectId = '';
    this.showTestCaseForm = false;
    this.editingTestCaseId = '';
    this.activeSprintTasks = [];
    this.activeSprintProgress = null;
    this.selectedSprintId = '';
    this.pendingUsers = [];
    this.developers = [];
    this.managers = [];
    this.devopsEngineers = [];
    this.testers = [];
    this.projectDevOpsAssignments = {};
    this.projectTesterAssignments = {};
    this.authData = { fullName: '', email: '', password: '', role: 'DEVELOPER', skills: '' };
    this.activeView = 'Overview';
  }

  openProjectForm(): void {
    this.modalError = '';
    this.editingProjectId = '';
    this.projectData = { name: '', description: '', startDate: '', deadline: '', managerId: '', repositoryUrl: '' };
    this.showProjectForm = true;
  }

  openProjectEdit(project: WorkspaceProject): void {
    this.modalError = '';
    this.editingProjectId = project.id;
    this.busy = true;
    this.api.project(project.id).subscribe({
      next: (detail) => {
        this.busy = false;
        this.projectData = {
          name: detail.name,
          description: detail.description,
          startDate: detail.startDate,
          deadline: detail.expectedEndDate ?? detail.deadline,
          managerId: '',
          repositoryUrl: detail.repositoryUrl ?? '',
        };
        this.showProjectForm = true;
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.handleWorkspaceError(error, 'Project details could not be loaded.'),
    });
  }

  openTaskForm(): void {
    this.modalError = '';
    this.editingTaskId = '';
    this.taskData = { projectId: '', title: '', description: '', assigneeId: '', priority: 'MEDIUM', storyPoints: 1, startDate: '', deadline: '' };
    for (const project of this.assignableProjects) this.loadProjectMembers(project.id);
    this.showTaskForm = true;
  }

  openTaskEdit(task: WorkspaceTask): void {
    this.modalError = '';
    this.editingTaskId = task.id;
    this.taskData = {
      projectId: task.projectId,
      title: task.title,
      description: task.description,
      assigneeId: task.assigneeId,
      priority: task.priority,
      storyPoints: task.storyPoints,
      startDate: task.startDate,
      deadline: task.dueDate,
    };
    this.showTaskForm = true;
  }

  openSprintForm(): void {
    this.modalError = '';
    this.editingSprintId = '';
    this.sprintData = { projectId: '', name: '', goal: '', description: '', startDate: '', endDate: '' };
    this.showSprintForm = true;
  }

  openSprintEdit(sprint: Sprint): void {
    this.modalError = '';
    this.editingSprintId = sprint.id;
    this.sprintData = {
      projectId: sprint.projectId,
      name: sprint.name,
      goal: sprint.goal ?? '',
      description: sprint.description ?? '',
      startDate: sprint.startDate,
      endDate: sprint.endDate,
    };
    this.showSprintForm = true;
  }

  closeModals(): void {
    this.showProjectForm = false;
    this.showTaskForm = false;
    this.showSprintForm = false;
    this.showTestCaseForm = false;
    this.modalError = '';
    this.editingProjectId = '';
    this.editingTaskId = '';
    this.editingSprintId = '';
  }

  createProject(): void {
    const { name, description, startDate, deadline, managerId, repositoryUrl } = this.projectData;
    const request = this.editingProjectId
      ? this.api.updateProject(this.editingProjectId, {
        name: name.trim(), description, startDate, expectedEndDate: deadline, repositoryUrl: repositoryUrl.trim() || null,
      })
      : this.api.createProject({ name: name.trim(), description, startDate, deadline, managerId, repositoryUrl: repositoryUrl.trim() });
    this.perform(request, this.editingProjectId ? 'Project updated.' : 'Project created.');
  }

  createTask(): void {
    const { projectId, title, description, assigneeId, priority, storyPoints, startDate, deadline } = this.taskData;
    const request = this.editingTaskId
      ? this.api.updateWorkspaceTask(this.editingTaskId, {
        title: title.trim(), description, priority, startDate, dueDate: deadline, storyPoints,
      })
      : this.api.createTask({
        projectId, title: title.trim(), description, assigneeId, priority, deadline, startDate, storyPoints,
      });
    this.perform(request, this.editingTaskId ? 'Task updated.' : 'Task assigned.');
  }

  createSprint(): void {
    const { projectId, name, goal, description, startDate, endDate } = this.sprintData;
    const request = this.editingSprintId
      ? this.api.updateSprint(this.editingSprintId, { name: name.trim(), goal, description, startDate, endDate })
      : this.api.createSprint({ projectId, name: name.trim(), goal, description, startDate, endDate });
    this.perform(request, this.editingSprintId ? 'Sprint updated.' : 'Sprint created.');
  }

  reviewUser(user: User, status: 'APPROVED' | 'REJECTED'): void {
    this.api.updateUserStatus(user.id, status).subscribe({
      next: () => {
        this.notice = `${user.fullName} ${status === 'APPROVED' ? 'approved' : 'declined'}.`;
        this.changeDetector.markForCheck();
        this.loadWorkspace();
      },
      error: (error: unknown) => this.setLoadError(error, 'Could not update this account.'),
    });
  }

  suspendUser(user: User): void {
    this.api.updateUserStatus(user.id, 'SUSPENDED').subscribe({
      next: () => {
        this.notice = `${user.fullName} suspended. They can no longer sign in or use the workspace.`;
        this.changeDetector.markForCheck();
        this.loadWorkspace();
      },
      error: (error: unknown) => this.setLoadError(error, 'Could not suspend this account.'),
    });
  }

  canSuspendUser(user: User): boolean {
    return user.role !== 'ADMIN' && user.status === 'APPROVED';
  }

  editUserRole(user: User): void {
    if (user.role !== 'ADMIN' && user.status === 'APPROVED') this.editingUserRoleId = user.id;
  }

  cancelUserRoleEdit(): void {
    this.editingUserRoleId = '';
  }

  setUserRole(user: User, event: Event): void {
    if (!(event.target instanceof HTMLSelectElement)) return;
    const role = event.target.value as Role;
    if (role === 'ADMIN' || !this.allRoles.includes(role) || role === user.role) {
      this.editingUserRoleId = '';
      return;
    }
    this.perform(this.api.updateUserRole(user.id, role), `${user.fullName}’s role updated.`, () => this.editingUserRoleId = '');
  }

  openProjectDetails(project: WorkspaceProject): void {
    this.selectedProjectId = this.selectedProjectId === project.id ? '' : project.id;
    if (this.selectedProjectId) {
      this.loadProjectMembers(project.id);
      if (this.isAdmin || this.isManager) {
        this.loadProjectTeamDirectories();
        this.loadProjectDevOpsAssignments(project.id);
        this.loadProjectTesterAssignments(project.id);
      }
    }
  }

  projectTasks(projectId: string): WorkspaceTask[] {
    return this.workspaceTasks.filter((task) => task.projectId === projectId);
  }

  private loadProjectTeamDirectories(): void {
    if (this.isAdmin) return;
    this.api.testers().subscribe({
      next: (items) => { this.testers = items; this.changeDetector.markForCheck(); },
      error: (error: unknown) => this.setLoadError(error, 'The tester directory could not be loaded.'),
    });
    this.api.devOpsEngineers().subscribe({
      next: (items) => { this.devopsEngineers = items; this.changeDetector.markForCheck(); },
      error: (error: unknown) => this.setLoadError(error, 'The DevOps directory could not be loaded.'),
    });
  }

  respondToTask(task: ProjectTask, status: 'ACCEPTED' | 'REJECTED'): void {
    this.api.respondToTask(task.id, status).subscribe({
      next: () => {
        this.notice = status === 'ACCEPTED' ? 'Task accepted. Your project manager has been notified.' : 'Task declined. Your project manager has been notified.';
        this.changeDetector.markForCheck();
        this.loadWorkspace();
      },
      error: (error: unknown) => this.setLoadError(error, 'Could not update this task.'),
    });
  }

  respondToWorkspaceTask(task: WorkspaceTask, decision: 'ACCEPTED' | 'DECLINED'): void {
    this.perform(this.api.respondToWorkspaceTask(task.id, decision), `Task ${decision.toLowerCase()}.`);
  }

  changeTaskWorkflowStatus(task: WorkspaceTask, status: WorkflowTaskStatus): void {
    if (!canTransitionTask(task, status, this.currentUser?.role as Role | undefined)) return;
    this.perform(this.api.changeTaskStatus(task.id, status), `“${task.title}” moved to ${this.statusLabel(status)}.`);
  }

  allowedTaskStatuses(task: WorkspaceTask): WorkflowTaskStatus[] {
    return allowedNextStatuses(task, this.currentUser?.role as Role | undefined);
  }

  archiveTask(task: WorkspaceTask): void {
    if (window.confirm(`Archive “${task.title}”?`)) {
      this.perform(this.api.archiveTask(task.id), `“${task.title}” archived.`);
    }
  }

  reassignTask(task: WorkspaceTask, event: Event): void {
    if (!(event.target instanceof HTMLSelectElement) || !event.target.value || event.target.value === task.assigneeId) return;
    this.perform(this.api.reassignTask(task.id, event.target.value), `“${task.title}” reassigned.`);
  }

  acknowledgeProject(project: WorkspaceProject): void {
    this.api.acknowledgeProject(project.id).subscribe({
      next: (updated) => {
        this.projects = this.projects.map((item) => item.id === project.id ? updated : item);
        this.notice = `You’ve acknowledged ${project.name}.`;
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.setLoadError(error, 'Could not acknowledge this project.'),
    });
  }

  assignmentPending(project: WorkspaceProject): boolean {
    return this.isManager && project.assignmentStatus === 'ASSIGNED';
  }

  respondToProject(project: WorkspaceProject, decision: 'ACCEPTED' | 'DECLINED'): void {
    this.perform(this.api.respondToProject(project.id, decision), `Project invitation ${decision.toLowerCase()}.`);
  }

  projectStatus(project: WorkspaceProject): ProjectWorkspaceStatus {
    return project.workspaceStatus ?? 'PLANNED';
  }

  changeProjectStatus(project: WorkspaceProject, status: ProjectWorkspaceStatus): void {
    this.perform(this.api.updateProjectStatus(project.id, status), `Project status changed to ${this.statusLabel(status)}.`);
  }

  assignProjectManager(project: WorkspaceProject, event: Event): void {
    if (!(event.target instanceof HTMLSelectElement) || !event.target.value) return;
    this.perform(this.api.assignProjectManager(project.id, event.target.value), 'Project manager reassigned.');
  }

  canDeleteProject(project: WorkspaceProject): boolean {
    return this.isAdmin && this.projectStatus(project) === 'COMPLETED';
  }

  deleteProject(project: WorkspaceProject): void {
    if (this.canDeleteProject(project) && window.confirm(`Delete “${project.name}”? This action cannot be undone.`)) {
      this.perform(this.api.deleteProject(project.id), 'Project deleted.');
    }
  }

  private loadTeamAssignments(): void {
    if (this.isManager) this.loadProjectTeamDirectories();
    for (const project of this.projects) {
      this.loadProjectMembers(project.id);
      this.loadProjectDevOpsAssignments(project.id);
      this.loadProjectTesterAssignments(project.id);
    }
  }

  loadProjectMembers(projectId: string): void {
    this.api.projectMembers(projectId).subscribe({
      next: (members) => {
        this.projectMembers = { ...this.projectMembers, [projectId]: members };
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.setLoadError(error, 'Project members could not be loaded.'),
    });
  }

  loadProjectDevOpsAssignments(projectId: string): void {
    this.api.projectDevOpsAssignees(projectId).subscribe({
      next: (assignments) => {
        this.projectDevOpsAssignments = { ...this.projectDevOpsAssignments, [projectId]: assignments };
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.setLoadError(error, 'DevOps assignments could not be loaded.'),
    });
  }

  assignDevOpsEngineer(project: WorkspaceProject): void {
    const userId = this.projectDevOpsEngineerId.trim();
    if (!userId || (!this.isAdmin && !this.isManager)) return;
    this.perform(this.api.assignProjectDevOpsEngineer(project.id, userId),
      'DevOps Engineer assigned to project.', () => this.loadProjectDevOpsAssignments(project.id));
    this.projectDevOpsEngineerId = '';
  }

  removeDevOpsEngineer(project: WorkspaceProject, userId: string): void {
    if ((!this.isAdmin && !this.isManager) || !userId.trim()) return;
    this.perform(this.api.removeProjectDevOpsEngineer(project.id, userId),
      'DevOps project access removed.', () => this.loadProjectDevOpsAssignments(project.id));
  }

  loadProjectTesterAssignments(projectId: string): void {
    this.api.projectTesterAssignees(projectId).subscribe({
      next: (assignments) => {
        this.projectTesterAssignments = { ...this.projectTesterAssignments, [projectId]: assignments };
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.setLoadError(error, 'Tester assignments could not be loaded.'),
    });
  }

  assignTester(project: WorkspaceProject): void {
    const userId = this.projectTesterId.trim();
    if (!userId || (!this.isAdmin && !this.isManager)) return;
    this.perform(this.api.assignProjectTester(project.id, userId),
      'Tester assigned to project.', () => this.loadProjectTesterAssignments(project.id));
    this.projectTesterId = '';
  }

  removeTester(project: WorkspaceProject, userId: string): void {
    if ((!this.isAdmin && !this.isManager) || !userId.trim()) return;
    this.perform(this.api.removeProjectTester(project.id, userId),
      'Tester project access removed.', () => this.loadProjectTesterAssignments(project.id));
  }

  addMember(project: WorkspaceProject): void {
    const userId = this.projectMemberId.trim();
    if (!userId) return;
    this.perform(this.api.addProjectMember(project.id, userId), 'Member added to project.', () => this.loadProjectMembers(project.id));
    this.projectMemberId = '';
  }

  removeMember(project: WorkspaceProject, userId: string): void {
    if (!userId.trim()) return;
    this.perform(this.api.removeProjectMember(project.id, userId), 'Member removed from project.', () => this.loadProjectMembers(project.id));
    this.projectRemoveMemberId = '';
  }

  showProjectAssignmentHistory(project: WorkspaceProject): void {
    this.historyProjectName = project.name;
    this.projectHistory = [];
    this.showProjectHistory = true;
    this.api.projectAssignmentHistory(project.id).subscribe({
      next: (history) => {
        this.projectHistory = history;
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.setLoadError(error, 'Project assignment history could not be loaded.'),
    });
  }

  closeProjectAssignmentHistory(): void {
    this.showProjectHistory = false;
    this.projectHistory = [];
    this.historyProjectName = '';
  }

  showTaskHistoryFor(task: WorkspaceTask): void {
    this.historyTaskTitle = task.title;
    this.taskHistory = [];
    this.showTaskHistory = true;
    this.api.taskHistory(task.id).subscribe({
      next: (history) => {
        this.taskHistory = history;
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.setLoadError(error, 'Task history could not be loaded.'),
    });
  }

  closeTaskHistory(): void {
    this.showTaskHistory = false;
    this.taskHistory = [];
    this.historyTaskTitle = '';
  }

  selectSprint(sprint: Sprint): void {
    this.selectedSprintId = sprint.id;
    this.sprintTaskId = '';
    this.loadSprintDetail(sprint.id);
  }

  changeSprintStatus(sprint: Sprint, event: Event): void {
    if (!(event.target instanceof HTMLSelectElement)) return;
    const status = event.target.value as SprintStatus;
    if (!['PLANNED', 'ACTIVE', 'COMPLETED'].includes(status)) return;
    this.perform(this.api.updateSprintStatus(sprint.id, status), 'Sprint status updated.');
  }

  addTaskToSprint(): void {
    if (!this.selectedSprintId || !this.sprintTaskId) return;
    this.perform(this.api.addTaskToSprint(this.selectedSprintId, this.sprintTaskId), 'Task added to sprint.');
    this.sprintTaskId = '';
  }

  removeTaskFromSprint(task: WorkspaceTask): void {
    if (!this.selectedSprintId) return;
    this.perform(this.api.removeTaskFromSprint(this.selectedSprintId, task.id), 'Task removed from sprint.');
  }

  archiveSprint(sprint: Sprint): void {
    if (window.confirm(`Archive “${sprint.name}”?`)) {
      this.perform(this.api.archiveSprint(sprint.id), 'Sprint archived.');
    }
  }

  loadTestCases(projectId: string): void {
    this.selectedTestCaseProjectId = projectId;
    this.testCases = [];
    this.executionsByCase = {};
    this.executionHistoryLoading = {};
    this.executingTestCaseId = '';
    this.savingExecution = false;
    if (!projectId) {
      this.changeDetector.markForCheck();
      return;
    }
    this.api.testCases(projectId).subscribe({
      next: (items) => {
        this.testCases = items;
        for (const item of items) this.loadTestExecutions(item.id);
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.setLoadError(error, 'Test cases could not be loaded.'),
    });
  }

  loadTestExecutions(testCaseId: string): void {
    this.executionHistoryLoading = { ...this.executionHistoryLoading, [testCaseId]: true };
    this.api.testExecutions(testCaseId).subscribe({
      next: (items) => {
        this.executionsByCase = { ...this.executionsByCase, [testCaseId]: items };
        this.executionHistoryLoading = { ...this.executionHistoryLoading, [testCaseId]: false };
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => {
        this.executionHistoryLoading = { ...this.executionHistoryLoading, [testCaseId]: false };
        this.setLoadError(error, 'Execution history could not be loaded.');
      },
    });
  }

  startExecution(testCase: TestCase): void {
    if (!['ADMIN', 'TESTER'].includes(this.currentUser?.role ?? '')) return;
    this.executingTestCaseId = testCase.id;
    this.executionData = { status: 'PASS', actualResult: '', notes: '' };
    this.savingExecution = false;
    this.failedTestCaseId = '';
    this.failedExecutionId = '';
    this.showBugForm = false;
  }

  saveExecution(testCase: TestCase): void {
    const actualResult = this.executionData.actualResult.trim();
    if (!actualResult || this.savingExecution) return;

    this.savingExecution = true;
    this.api.createTestExecution({
      testCaseId: testCase.id,
      ...this.executionData,
      actualResult,
      notes: this.executionData.notes.trim(),
    }).subscribe({
      next: (execution) => {
        this.savingExecution = false;
        this.notice = 'Execution recorded: ' + execution.status + '.';
        this.executingTestCaseId = '';
        this.loadTestExecutions(testCase.id);
        if (execution.status === 'FAIL') {
          this.failedTestCaseId = testCase.id;
          this.failedExecutionId = execution.id;
          this.bugData = { title: 'Bug: ' + testCase.title, description: '', severity: 'MEDIUM' };
        } else {
          this.failedTestCaseId = '';
          this.failedExecutionId = '';
        }
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => {
        this.savingExecution = false;
        this.setLoadError(error, 'Test execution could not be saved.');
      },
    });
  }

  openBugForm(testCase: TestCase): void {
    this.failedTestCaseId = testCase.id;
    this.showBugForm = true;
    if (!this.bugData.title) this.bugData.title = 'Bug: ' + testCase.title;
  }

  saveBugReport(): void {
    this.api.createBugReport({ testCaseId: this.failedTestCaseId, executionId: this.failedExecutionId, ...this.bugData }).subscribe({
      next: () => {
        this.notice = 'Bug report created and the assigned Developer was notified.';
        this.showBugForm = false;
        this.failedTestCaseId = '';
        this.failedExecutionId = '';
        this.loadBugReports(this.selectedTestCaseProjectId);
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.setLoadError(error, 'Bug report could not be created.'),
    });
  }

  loadBugReports(projectId: string): void {
    this.selectedBugProjectId = projectId;
    if (!projectId) { this.bugReports = []; return; }
    this.api.bugReports(projectId).subscribe({
      next: (items) => { this.bugReports = items; this.changeDetector.markForCheck(); },
      error: (error: unknown) => this.setLoadError(error, 'Bug reports could not be loaded.'),
    });
  }

  changeBugStatus(bug: BugReport, status: BugReportStatus): void {
    this.api.updateBugReportStatus(bug.id, status).subscribe({
      next: (updated) => {
        this.bugReports = this.bugReports.map((item) => item.id === updated.id ? updated : item);
        this.notice = 'Bug status updated to ' + status.replaceAll('_', ' ') + '.';
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.setLoadError(error, 'Bug status could not be updated.'),
    });
  }

  openTestCaseForm(testCase?: TestCase): void {
    this.modalError = '';
    this.editingTestCaseId = testCase?.id ?? '';
    this.testCaseData = testCase ? { taskId: testCase.taskId ?? '', title: testCase.title, description: testCase.description, preconditions: testCase.preconditions ?? '', testSteps: testCase.testSteps, expectedResult: testCase.expectedResult, priority: testCase.priority } : { taskId: '', title: '', description: '', preconditions: '', testSteps: '', expectedResult: '', priority: 'MEDIUM' };
    this.showTestCaseForm = true;
    this.loadTestCaseTasks(this.selectedTestCaseProjectId);
  }

  loadTestCaseTasks(projectId: string): void {
    if (!projectId) { this.testCaseTasks = []; return; }
    this.api.testCaseTasks(projectId).subscribe({
      next: (items) => { this.testCaseTasks = items; this.changeDetector.markForCheck(); },
      error: (error: unknown) => this.modalError = this.errorMessage(error, 'Project tasks could not be loaded for testing.'),
    });
  }

  selectTestCaseTask(taskId: string): void {
    this.testCaseData.taskId = taskId;
    const task = this.testCaseTasks.find((item) => item.id === taskId);
    if (task) {
      if (!this.testCaseData.title.trim()) this.testCaseData.title = `Test: ${task.title}`;
      if (!this.testCaseData.description.trim()) this.testCaseData.description = task.description;
    }
  }

  get selectedTestCaseTask(): TestCaseTaskOption | undefined {
    return this.testCaseTasks.find((task) => task.id === this.testCaseData.taskId);
  }

  saveTestCase(): void {
    const request = { projectId: this.selectedTestCaseProjectId, ...this.testCaseData, title: this.testCaseData.title.trim(), description: this.testCaseData.description.trim(), testSteps: this.testCaseData.testSteps.trim(), expectedResult: this.testCaseData.expectedResult.trim() };
    const action = this.editingTestCaseId ? this.api.updateTestCase(this.editingTestCaseId, request) : this.api.createTestCase(request);
    this.busy = true;
    action.subscribe({
      next: () => { this.busy = false; this.showTestCaseForm = false; this.notice = this.editingTestCaseId ? 'Test case updated.' : 'Test case created.'; this.loadTestCases(this.selectedTestCaseProjectId); this.changeDetector.markForCheck(); },
      error: (error: unknown) => { this.busy = false; this.modalError = this.errorMessage(error, 'The test case could not be saved.'); this.changeDetector.markForCheck(); },
    });
  }

  archiveTestCase(testCase: TestCase): void {
    if (!window.confirm(`Archive “${testCase.title}”?`)) return;
    this.api.archiveTestCase(testCase.id).subscribe({
      next: () => { this.notice = 'Test case archived.'; this.loadTestCases(this.selectedTestCaseProjectId); },
      error: (error: unknown) => this.setLoadError(error, 'The test case could not be archived.'),
    });
  }
  markRead(item: NotificationItem): void {
    if (item.read) return;
    this.api.markNotificationRead(item.id).subscribe({
      next: () => {
        item.read = true;
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.setLoadError(error, 'Could not update this notification.'),
    });
  }

  markAllRead(): void {
    this.api.markAllNotificationsRead().subscribe({
      next: () => {
        this.notifications = this.notifications.map((item) => ({ ...item, read: true }));
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.setLoadError(error, 'Could not update notifications.'),
    });
  }

  initials(name: string): string {
    return name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0].toUpperCase()).join('');
  }

  roleLabel(role: string): string {
    return ({ ADMIN: 'Administrator', PROJECT_MANAGER: 'Project Manager', DEVELOPER: 'Developer', TESTER: 'Tester', DEVOPS_ENGINEER: 'DevOps Engineer' } as Record<string, string>)[role] ?? role;
  }

  statusLabel(status: string): string {
    return status.replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase());
  }

  statusClass(status: string): string {
    return `status-pill status-${status.toLowerCase().replaceAll('_', '-')}`;
  }

  dateLabel(value?: string): string {
    if (!value) return '—';
    const date = new Date(`${value.slice(0, 10)}T00:00:00`);
    return Number.isNaN(date.getTime()) ? '—' : new Intl.DateTimeFormat('en', { month: 'short', day: 'numeric', year: 'numeric' }).format(date);
  }

  timeAgo(value: string): string {
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return '';
    const minutes = Math.max(0, Math.floor((Date.now() - date.getTime()) / 60000));
    if (minutes < 1) return 'Just now';
    if (minutes < 60) return `${minutes}m ago`;
    const hours = Math.floor(minutes / 60);
    if (hours < 24) return `${hours}h ago`;
    const days = Math.floor(hours / 24);
    return days < 7 ? `${days}d ago` : this.dateLabel(value);
  }

  avatarColor(index: number): string {
    return `avatar avatar-color-${index % 5}`;
  }

  activityColor(index: number): string {
    return `activity-avatar activity-color-${index % 4}`;
  }

  private setSessionUser(user: User): void {
    this.currentUser = user;
    this.authenticated = true;
    this.authError = '';
    this.changeDetector.markForCheck();
  }

  private loadWorkspace(): void {
    this.loadError = '';
    const role = this.currentUser?.role;
    const ownerId = this.currentUser?.id;
    if (!ownerId) return;
    const safe = <T>(request: Observable<T>, fallback: T, message: string): Observable<T> =>
      request.pipe(catchError((error: unknown) => {
        if (this.currentUser?.id === ownerId && !this.loadError) this.loadError = this.errorMessage(error, message);
        return of(fallback);
      }));
    const userRequest = role === 'ADMIN'
      ? safe(this.api.users(), [] as User[], 'The administrator user list could not be loaded.')
      : of([] as User[]);
    const canManageProjectTeam = ['ADMIN', 'PROJECT_MANAGER'].includes(role ?? '');
    const developerRequest = canManageProjectTeam
      ? safe(this.api.developers(), [] as User[], 'The developer directory could not be loaded.')
      : of([] as User[]);
    forkJoin({
      projects: safe(this.api.projects(), [] as WorkspaceProject[], 'Projects could not be loaded.'),
      tasks: safe(this.api.tasks(), [] as ProjectTask[], 'Tasks could not be loaded.'),
      workspaceTasks: this.canReadWorkspaceTasks
        ? safe(this.api.workspaceTasks(), [] as WorkspaceTask[], 'Workspace tasks could not be loaded.')
        : of([] as WorkspaceTask[]),
      sprints: this.canReadSprints
        ? safe(this.api.sprints(), [] as Sprint[], 'Sprints could not be loaded.')
        : of([] as Sprint[]),
      notifications: safe(this.api.notifications(), [] as NotificationItem[], 'Notifications could not be loaded.'),
      users: userRequest,
      developers: developerRequest,
    }).subscribe({
      next: ({ projects, tasks, workspaceTasks, sprints, notifications, users, developers }) => {
        if (this.currentUser?.id !== ownerId) return;
        this.projects = projects;
        this.tasks = tasks;
        this.workspaceTasks = workspaceTasks;
        this.sprints = sprints;
        this.notifications = notifications;
        this.users = users;
        this.pendingUsers = this.users.filter((user) => user.status === 'PENDING');
        this.developers = developers;
        this.managers = this.users.filter((user) => user.role === 'PROJECT_MANAGER' && user.status === 'APPROVED');
        this.devopsEngineers = this.users.filter((user) => user.role === 'DEVOPS_ENGINEER' && user.status === 'APPROVED');
        this.testers = this.users.filter((user) => user.role === 'TESTER' && user.status === 'APPROVED');
        if (!this.selectedSprintId || !this.sprints.some((sprint) => sprint.id === this.selectedSprintId)) {
          this.selectedSprintId = this.sprints[0]?.id ?? '';
        }
        this.changeDetector.markForCheck();
        if (this.selectedSprintId && this.canReadSprints) this.loadSprintDetail(this.selectedSprintId);
      },
      error: (error: unknown) => {
        if (this.currentUser?.id === ownerId) {
          this.setLoadError(error, 'Workspace data could not be loaded. Check your connection and try again.');
        }
      },
    });
  }

  private loadSprintDetail(sprintId: string): void {
    this.activeSprintProgress = null;
    this.activeSprintTasks = [];
    this.api.sprint(sprintId).subscribe({
      next: (detail) => {
        if (this.selectedSprintId !== sprintId) return;
        this.sprints = this.sprints.map((item) => item.id === sprintId ? detail : item);
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.setLoadError(error, 'Sprint details could not be loaded.'),
    });
    this.api.sprintProgress(sprintId).subscribe({
      next: (progress) => {
        if (this.selectedSprintId === sprintId) {
          this.activeSprintProgress = progress;
          this.changeDetector.markForCheck();
        }
      },
      error: (error: unknown) => this.setLoadError(error, 'Sprint progress could not be loaded.'),
    });
    this.api.sprintTasks(sprintId).subscribe({
      next: (tasks) => {
        if (this.selectedSprintId === sprintId) {
          this.activeSprintTasks = tasks;
          this.changeDetector.markForCheck();
        }
      },
      error: (error: unknown) => this.setLoadError(error, 'Sprint tasks could not be loaded.'),
    });
  }

  private perform(request: Observable<unknown>, message: string, afterSuccess?: () => void): void {
    this.busy = true;
    this.notice = '';
    request.subscribe({
      next: () => {
        this.busy = false;
        this.notice = message;
        this.closeModals();
        afterSuccess?.();
        this.changeDetector.markForCheck();
        this.loadWorkspace();
      },
      error: (error: unknown) => this.handleWorkspaceError(error, 'The requested change could not be saved.'),
    });
  }

  private handleWorkspaceError(error: unknown, fallback: string): void {
    this.busy = false;
    const message = this.errorMessage(error, fallback);
    if (this.showProjectForm || this.showTaskForm || this.showSprintForm) this.modalError = message;
    else this.loadError = message;
    this.changeDetector.markForCheck();
  }

  private handleAuthError(error: unknown): void {
    this.busy = false;
    this.authError = this.errorMessage(error, 'Something went wrong. Please try again.');
    this.changeDetector.markForCheck();
  }

  private setLoadError(error: unknown, fallback: string): void {
    this.loadError = this.errorMessage(error, fallback);
    this.changeDetector.markForCheck();
  }

  private errorMessage(error: unknown, fallback: string): string {
    if (typeof error === 'object' && error !== null && 'error' in error) {
      const body = (error as { error?: { message?: unknown } }).error;
      if (typeof body?.message === 'string') return body.message;
    }
    return fallback;
  }
}
