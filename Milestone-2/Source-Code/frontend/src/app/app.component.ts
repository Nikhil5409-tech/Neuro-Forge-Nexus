import { ChangeDetectorRef, Component, OnDestroy, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom, Observable, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { AuthService } from './core/auth/auth.service';
import { AuthUser, UserRole } from './core/auth/auth.models';
import { KanbanBoardComponent } from './kanban/kanban-board.component';
import { TaskCard } from './kanban/kanban.models';
import { NotificationItem, Project, Sprint, TaskHistory, WorkspaceApiService } from './workspace-api.service';

type View = 'Overview' | 'Projects' | 'Approvals' | 'Users' | 'Tasks' | 'My tasks' | 'Sprints' | 'Kanban' | 'Notifications';
type UserStatus = 'APPROVED' | 'REJECTED' | 'SUSPENDED';

interface NavItem {
  label: View;
  icon: string;
  roles: UserRole[];
}

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [FormsModule, KanbanBoardComponent],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css',
})
export class AppComponent implements OnInit, OnDestroy {
  private readonly auth = inject(AuthService);
  private readonly api = inject(WorkspaceApiService);
  private readonly changeDetector = inject(ChangeDetectorRef);

  readonly allRoles: UserRole[] = ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER'];
  readonly navItems: NavItem[] = [
    { label: 'Overview', icon: '◫', roles: this.allRoles },
    { label: 'Projects', icon: '▦', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER'] },
    { label: 'Approvals', icon: '✓', roles: ['ADMIN'] },
    { label: 'Users', icon: '♙', roles: ['ADMIN'] },
    { label: 'Tasks', icon: '☷', roles: ['ADMIN', 'PROJECT_MANAGER'] },
    { label: 'My tasks', icon: '↗', roles: ['DEVELOPER'] },
    { label: 'Sprints', icon: '◷', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER'] },
    { label: 'Kanban', icon: '▤', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER'] },
    { label: 'Notifications', icon: '♧', roles: this.allRoles },
  ];

  registering = false;
  loading = false;
  busy = false;
  menuOpen = false;
  activeView: View = 'Overview';
  authError = '';
  authSuccess = '';
  loadError = '';
  notice = '';
  currentUser: AuthUser | null = null;
  users: AuthUser[] = [];
  projects: Project[] = [];
  tasks: TaskCard[] = [];
  sprints: Sprint[] = [];
  notifications: NotificationItem[] = [];
  taskHistory: TaskHistory[] = [];
  historyTaskTitle = '';
  selectedSprintId = '';
  activeSprintProgress: { totalTasks: number; completedTasks: number; remainingTasks: number; completionPercentage: number } | null = null;
  activeSprintTasks: TaskCard[] = [];
  projectQuery = '';
  userQuery = '';
  showProjectForm = false;
  showTaskForm = false;
  showSprintForm = false;
  editingTaskId = '';
  projectMemberId = '';
  projectRemoveMemberId = '';
  editingProjectId = '';
  editingSprintId = '';
  sprintTaskId = '';

  authData = { fullName: '', email: '', password: '', role: 'DEVELOPER' as Exclude<UserRole, 'ADMIN'> };
  projectData = { name: '', description: '', startDate: '', expectedEndDate: '', managerId: '' };
  taskData = { projectId: '', title: '', description: '', assigneeId: '', priority: 'MEDIUM', startDate: '', dueDate: '' };
  sprintData = { projectId: '', name: '', goal: '', description: '', startDate: '', endDate: '' };
  private readonly popStateHandler = (): void => {
    this.activeView = this.viewFromPath(window.location.pathname);
    this.changeDetector.markForCheck();
  };

  get user(): AuthUser | null {
    return this.currentUser;
  }

  get authenticated(): boolean {
    return this.auth.authenticated();
  }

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

  get pendingUsers(): AuthUser[] {
    return this.users.filter((user) => user.accountStatus === 'PENDING');
  }

  get pendingCount(): number {
    return this.pendingUsers.length;
  }

  get unreadCount(): number {
    return this.notifications.filter((item) => !item.read).length;
  }

  get isAdmin(): boolean {
    return this.currentUser?.role === 'ADMIN';
  }

  get isManager(): boolean {
    return this.currentUser?.role === 'PROJECT_MANAGER';
  }

  get canCreateProject(): boolean {
    return this.isAdmin;
  }

  get canCreateTask(): boolean {
    return this.isAdmin || this.isManager;
  }

  get canReadSprints(): boolean {
    return ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER'].includes(this.currentUser?.role ?? '');
  }

  get canReadTasks(): boolean {
    return this.canReadSprints;
  }

  get approvedManagers(): AuthUser[] {
    return this.users.filter((item) => item.role === 'PROJECT_MANAGER' && item.accountStatus === 'APPROVED');
  }

  get taskAssignees(): { id: string; name: string }[] {
    const byId = new Map<string, string>();
    for (const task of this.tasks) {
      if (!this.taskData.projectId || task.projectId === this.taskData.projectId) byId.set(task.assigneeId, task.assigneeName);
    }
    if (this.isAdmin) {
      for (const user of this.users) {
        if (user.role === 'DEVELOPER' && user.accountStatus === 'APPROVED') byId.set(user.id, user.fullName);
      }
    }
    return [...byId].map(([id, name]) => ({ id, name })).sort((a, b) => a.name.localeCompare(b.name));
  }

  get knownDevelopers(): { id: string; name: string }[] {
    const byId = new Map<string, string>();
    for (const task of this.tasks) byId.set(task.assigneeId, task.assigneeName);
    if (this.isAdmin) {
      for (const person of this.users) {
        if (person.role === 'DEVELOPER' && person.accountStatus === 'APPROVED') byId.set(person.id, person.fullName);
      }
    }
    return [...byId].map(([id, name]) => ({ id, name })).sort((a, b) => a.name.localeCompare(b.name));
  }

  get assignableProjects(): Project[] {
    return this.projects.filter((project) => this.isAdmin || project.assignmentStatus === 'ACCEPTED');
  }

  get filteredProjects(): Project[] {
    const term = this.projectQuery.trim().toLowerCase();
    return this.projects.filter((project) => `${project.name} ${project.description} ${project.managerName ?? ''}`.toLowerCase().includes(term));
  }

  get filteredUsers(): AuthUser[] {
    const term = this.userQuery.trim().toLowerCase();
    return this.users.filter((user) => `${user.fullName} ${user.email} ${user.role} ${user.accountStatus}`.toLowerCase().includes(term));
  }

  get projectForTask(): Project | undefined {
    return this.projects.find((project) => project.id === this.taskData.projectId);
  }

  get selectedSprint(): Sprint | undefined {
    return this.sprints.find((sprint) => sprint.id === this.selectedSprintId);
  }

  get sprintTasks(): TaskCard[] {
    return this.activeSprintTasks;
  }

  get sprintProgress(): { totalTasks: number; completedTasks: number; remainingTasks: number; completionPercentage: number } {
    const sprint = this.selectedSprint;
    return this.activeSprintProgress ?? {
      totalTasks: sprint?.totalTasks ?? 0,
      completedTasks: sprint?.completedTasks ?? 0,
      remainingTasks: sprint?.remainingTasks ?? 0,
      completionPercentage: sprint?.completionPercentage ?? 0,
    };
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

  ngOnInit(): void {
    this.activeView = this.viewFromPath(window.location.pathname);
    window.addEventListener('popstate', this.popStateHandler);
    if (!this.auth.authenticated()) return;
    this.loading = true;
    this.auth.loadCurrentUser().subscribe({
      next: (user) => {
        this.setUser(user);
        this.loadWorkspace();
      },
      error: () => {
        this.auth.clearSession();
        this.loading = false;
        this.changeDetector.markForCheck();
      },
    });
  }

  ngOnDestroy(): void {
    window.removeEventListener('popstate', this.popStateHandler);
  }

  toggleAuthMode(): void {
    this.registering = !this.registering;
    this.authError = '';
    this.authSuccess = '';
  }

  submitAuth(): void {
    this.authError = '';
    this.authSuccess = '';
    if (this.registering) {
      if (this.authData.fullName.trim().length < 2 || this.authData.password.length < 12 || this.authData.password.length > 72) {
        this.authError = 'Enter your name and a password between 12 and 72 characters.';
        return;
      }
      this.busy = true;
      this.auth.register({
        fullName: this.authData.fullName.trim(),
        email: this.authData.email.trim(),
        password: this.authData.password,
        role: this.authData.role,
      }).subscribe({
        next: () => {
          this.busy = false;
          this.authSuccess = 'Your request is in. An admin must approve your account before you can sign in.';
          this.registering = false;
          this.authData.password = '';
          this.changeDetector.markForCheck();
        },
        error: (error: unknown) => this.handleError(error, 'Could not create your account. Check the details and try again.', true),
      });
      return;
    }

    this.busy = true;
    this.auth.login({ email: this.authData.email.trim(), password: this.authData.password }).subscribe({
      next: (response) => {
        this.authData.password = '';
        this.setUser(response.user);
        this.loadWorkspace();
      },
      error: (error: unknown) => this.handleError(error, 'Sign-in failed. Check your credentials and try again.', true),
    });
  }

  navigate(view: View): void {
    this.activeView = view;
    this.menuOpen = false;
    this.notice = '';
    window.history.pushState(null, '', this.pathForView(view));
  }

  logout(): void {
    this.auth.clearSession();
    this.currentUser = null;
    this.busy = false;
    this.closeModals();
    this.projects = [];
    this.tasks = [];
    this.sprints = [];
    this.notifications = [];
    this.users = [];
    this.activeView = 'Overview';
  }

  refresh(): void {
    this.loadWorkspace();
  }

  openProjectForm(): void {
    this.editingProjectId = '';
    this.projectData = { name: '', description: '', startDate: '', expectedEndDate: '', managerId: '' };
    this.showProjectForm = true;
  }

  openProjectEdit(project: Project): void {
    this.editingProjectId = project.id;
    this.busy = true;
    this.showProjectForm = true;
    this.api.project(project.id).subscribe({
      next: (detail) => {
        this.busy = false;
        this.projectData = {
          name: detail.name,
          description: detail.description,
          startDate: detail.startDate,
          expectedEndDate: detail.expectedEndDate,
          managerId: '',
        };
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.handleError(error, 'Project details could not be loaded.'),
    });
  }

  openTaskForm(): void {
    this.editingTaskId = '';
    this.taskData = { projectId: '', title: '', description: '', assigneeId: '', priority: 'MEDIUM', startDate: '', dueDate: '' };
    this.showTaskForm = true;
  }

  openTaskEdit(task: TaskCard): void {
    this.editingTaskId = task.id;
    this.busy = true;
    this.showTaskForm = true;
    this.api.task(task.id).subscribe({
      next: (detail) => {
        this.busy = false;
        this.taskData = {
          projectId: detail.projectId,
          title: detail.title,
          description: detail.description,
          assigneeId: detail.assigneeId,
          priority: detail.priority,
          startDate: detail.startDate,
          dueDate: detail.dueDate,
        };
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.handleError(error, 'Task details could not be loaded.'),
    });
  }

  openSprintForm(): void {
    this.editingSprintId = '';
    this.sprintData = { projectId: '', name: '', goal: '', description: '', startDate: '', endDate: '' };
    this.showSprintForm = true;
  }

  openSprintEdit(sprint: Sprint): void {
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
    this.editingProjectId = '';
    this.editingSprintId = '';
    this.editingTaskId = '';
  }

  createProject(): void {
    const { name, description, startDate, expectedEndDate, managerId } = this.projectData;
    const request = this.editingProjectId
      ? this.api.updateProject(this.editingProjectId, { name: name.trim(), description, startDate, expectedEndDate })
      : this.api.createProject({ name: name.trim(), description, startDate, expectedEndDate, managerId });
    this.perform(request, this.editingProjectId ? 'Project updated.' : 'Project created.');
  }

  deleteProject(project: Project): void {
    if (window.confirm(`Delete “${project.name}”? This action cannot be undone.`)) {
      this.perform(this.api.deleteProject(project.id), 'Project deleted.');
    }
  }

  createTask(): void {
    const { title, description, priority, startDate, dueDate, projectId, assigneeId } = this.taskData;
    const request = this.editingTaskId
      ? this.api.updateTask(this.editingTaskId, { title: title.trim(), description, priority, startDate, dueDate })
      : this.api.createTask({ title: title.trim(), description, priority, startDate, dueDate, projectId, assigneeId });
    this.perform(request, this.editingTaskId ? 'Task updated.' : 'Task assigned.');
  }

  createSprint(): void {
    const { name, goal, description, startDate, endDate, projectId } = this.sprintData;
    const request = this.editingSprintId
      ? this.api.updateSprint(this.editingSprintId, { name: name.trim(), goal, description, startDate, endDate })
      : this.api.createSprint({ projectId, name: name.trim(), goal, description, startDate, endDate });
    this.perform(request, this.editingSprintId ? 'Sprint updated.' : 'Sprint created.');
  }

  reviewUser(user: AuthUser, status: UserStatus): void {
    this.perform(this.api.updateUserStatus(user.id, status, status === 'APPROVED' ? 'Approved by administrator' : status === 'REJECTED' ? 'Declined by administrator' : 'Suspended by administrator'), `${user.fullName} updated.`);
  }

  setUserRole(user: AuthUser, event: Event): void {
    if (!(event.target instanceof HTMLSelectElement)) return;
    const role = event.target.value as UserRole;
    if (!this.allRoles.includes(role) || role === user.role) return;
    this.perform(this.api.updateUserRole(user.id, role), `${user.fullName}’s role updated.`);
  }

  respondToProject(project: Project, decision: 'ACCEPTED' | 'DECLINED'): void {
    this.perform(this.api.respondToProject(project.id, decision), `Project invitation ${decision.toLowerCase()}.`);
  }

  changeProjectStatus(project: Project, status: string): void {
    this.perform(this.api.updateProjectStatus(project.id, status), `Project status changed to ${this.label(status)}.`);
  }

  assignManager(project: Project, event: Event): void {
    if (!(event.target instanceof HTMLSelectElement) || !event.target.value) return;
    this.perform(this.api.assignProjectManager(project.id, event.target.value), 'Project manager reassigned.');
  }

  addMember(project: Project): void {
    if (!this.projectMemberId.trim()) return;
    this.perform(this.api.addProjectMember(project.id, this.projectMemberId.trim()), 'Member added to project.');
    this.projectMemberId = '';
  }

  removeMember(project: Project, memberId: string): void {
    if (!memberId.trim()) return;
    this.perform(this.api.removeProjectMember(project.id, memberId), 'Member removed from project.');
    this.projectRemoveMemberId = '';
  }

  respondToTask(task: TaskCard, decision: 'ACCEPTED' | 'DECLINED'): void {
    this.perform(this.api.respondToTask(task.id, decision), `Task ${decision.toLowerCase()}.`);
  }

  archiveTask(task: TaskCard): void {
    this.perform(this.api.archiveTask(task.id), `“${task.title}” archived.`);
  }

  reassignTask(task: TaskCard, event: Event): void {
    if (!(event.target instanceof HTMLSelectElement) || !event.target.value) return;
    if (event.target.value === task.assigneeId) return;
    this.perform(this.api.reassignTask(task.id, event.target.value), `“${task.title}” reassigned.`);
  }

  changeSprintStatus(sprint: Sprint, event: Event): void {
    if (!(event.target instanceof HTMLSelectElement)) return;
    this.perform(this.api.updateSprintStatus(sprint.id, event.target.value), `Sprint status updated.`);
  }

  selectSprint(sprint: Sprint): void {
    this.selectedSprintId = sprint.id;
    this.sprintTaskId = '';
    this.activeSprintTasks = [];
    this.loadSprintDetail(sprint.id);
  }

  addTaskToSprint(): void {
    if (!this.selectedSprintId || !this.sprintTaskId) return;
    this.perform(this.api.addTaskToSprint(this.selectedSprintId, this.sprintTaskId), 'Task added to sprint.');
    this.sprintTaskId = '';
  }

  removeTaskFromSprint(task: TaskCard): void {
    this.perform(this.api.removeTaskFromSprint(this.selectedSprintId, task.id), 'Task removed from sprint.');
  }

  archiveSprint(sprint: Sprint): void {
    if (window.confirm(`Archive “${sprint.name}”?`)) {
      this.perform(this.api.archiveSprint(sprint.id), 'Sprint archived.');
    }
  }

  markRead(item: NotificationItem): void {
    if (item.read) return;
    this.api.markNotificationRead(item.id).subscribe({
      next: () => {
        item.read = true;
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.handleError(error, 'Could not mark this notification as read.'),
    });
  }

  showHistory(task: TaskCard): void {
    this.historyTaskTitle = task.title;
    this.taskHistory = [];
    this.api.taskHistory(task.id).subscribe({
      next: (history) => {
        this.taskHistory = history;
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.handleError(error, 'Task history could not be loaded.'),
    });
  }

  closeHistory(): void {
    this.taskHistory = [];
    this.historyTaskTitle = '';
  }

  initials(name: string): string {
    return name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0].toUpperCase()).join('');
  }

  roleLabel(role: string): string {
    return ({
      ADMIN: 'Administrator',
      PROJECT_MANAGER: 'Project Manager',
      DEVELOPER: 'Developer',
      TESTER: 'Tester',
      DEVOPS_ENGINEER: 'DevOps Engineer',
    } as Record<string, string>)[role] ?? role;
  }

  label(value: string | null | undefined): string {
    return (value ?? '—').replaceAll('_', ' ').toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase());
  }

  statusClass(status: string | null | undefined): string {
    return `status-pill status-${(status ?? 'unknown').toLowerCase().replaceAll('_', '-')}`;
  }

  dateLabel(value?: string | null): string {
    if (!value) return '—';
    const date = new Date(`${value.slice(0, 10)}T00:00:00`);
    return Number.isNaN(date.getTime()) ? '—' : new Intl.DateTimeFormat('en', { month: 'short', day: 'numeric', year: 'numeric' }).format(date);
  }

  timeAgo(value: string): string {
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return '';
    const minutes = Math.max(0, Math.floor((Date.now() - date.getTime()) / 60_000));
    if (minutes < 1) return 'Just now';
    if (minutes < 60) return `${minutes}m ago`;
    const hours = Math.floor(minutes / 60);
    return hours < 24 ? `${hours}h ago` : this.dateLabel(value);
  }

  avatarColor(index: number): string {
    return `avatar avatar-color-${index % 5}`;
  }

  assignmentPending(project: Project): boolean {
    return this.isManager && project.assignmentStatus === 'ASSIGNED';
  }

  projectStatusOptions(project: Project): string[] {
    switch (project.status) {
      case 'PLANNED': return ['PLANNED', 'ACTIVE'];
      case 'ACTIVE': return ['ACTIVE', 'COMPLETED'];
      case 'COMPLETED': return ['COMPLETED', 'ACTIVE'];
      default: return [project.status];
    }
  }

  canDeleteProject(project: Project): boolean {
    return this.isAdmin && project.status === 'COMPLETED';
  }

  canSuspend(user: AuthUser): boolean {
    return user.role !== 'ADMIN' && user.accountStatus === 'APPROVED';
  }

  private setUser(user: AuthUser): void {
    this.currentUser = user;
    this.authError = '';
    this.loading = false;
    this.busy = false;
    this.changeDetector.markForCheck();
  }

  private loadWorkspace(): void {
    const userId = this.currentUser?.id;
    if (!userId) return;
    this.loading = true;
    this.loadError = '';
    const safe = <T>(request: Observable<T>, fallback: T, description: string) => request.pipe(
      catchError((error: unknown) => {
        if (this.currentUser?.id === userId && !this.loadError) this.loadError = this.errorMessage(error, description);
        return of(fallback);
      }),
    );
    const requests: Promise<unknown>[] = [
      firstValueFrom(safe(this.api.projects(), [] as Project[], 'Projects could not be loaded.')),
      this.canReadTasks
        ? firstValueFrom(safe(this.api.allTasks(), [] as TaskCard[], 'Tasks could not be loaded.'))
        : Promise.resolve([] as TaskCard[]),
      this.canReadSprints
        ? firstValueFrom(safe(this.api.sprints(), [] as Sprint[], 'Sprints could not be loaded.'))
        : Promise.resolve([] as Sprint[]),
      firstValueFrom(safe(this.api.notifications(), [] as NotificationItem[], 'Notifications could not be loaded.')),
      this.isAdmin
        ? firstValueFrom(safe(this.api.adminUsers(), [] as AuthUser[], 'The administrator user list could not be loaded.'))
        : Promise.resolve([] as AuthUser[]),
    ];
    Promise.all(requests).then(([projects, tasks, sprints, notifications, users]) => {
      if (this.currentUser?.id !== userId) return;
      this.projects = projects as Project[];
      this.tasks = tasks as TaskCard[];
      this.sprints = sprints as Sprint[];
      this.notifications = notifications as NotificationItem[];
      this.users = users as AuthUser[];
      if (!this.selectedSprintId || !this.sprints.some((sprint) => sprint.id === this.selectedSprintId)) {
        this.selectedSprintId = this.sprints[0]?.id ?? '';
      }
      this.loading = false;
      this.changeDetector.markForCheck();
      if (this.selectedSprintId) this.loadSprintDetail(this.selectedSprintId);
    });
  }

  private loadSprintDetail(id: string): void {
    this.activeSprintProgress = null;
    this.activeSprintTasks = [];
    this.api.sprint(id).subscribe({
      next: (detail) => {
        if (this.selectedSprintId === id) {
          this.sprints = this.sprints.map((sprint) => sprint.id === id ? detail : sprint);
          this.changeDetector.markForCheck();
        }
      },
      error: (error: unknown) => this.handleError(error, 'Sprint details could not be loaded.'),
    });
    this.api.sprintProgress(id).subscribe({
      next: (progress) => {
        if (this.selectedSprintId === id) {
          this.activeSprintProgress = progress;
          this.changeDetector.markForCheck();
        }
      },
      error: (error: unknown) => this.handleError(error, 'Sprint progress could not be loaded.'),
    });
    this.api.sprintTasks(id).subscribe({
      next: (tasks) => {
        if (this.selectedSprintId === id) {
          this.activeSprintTasks = tasks;
          this.changeDetector.markForCheck();
        }
      },
      error: (error: unknown) => this.handleError(error, 'Sprint tasks could not be loaded.'),
    });
  }

  private perform(request: Observable<unknown>, message: string): void {
    this.busy = true;
    this.notice = '';
    request.subscribe({
      next: () => {
        this.busy = false;
        this.notice = message;
        this.closeModals();
        this.changeDetector.markForCheck();
        this.loadWorkspace();
      },
      error: (error: unknown) => this.handleError(error, 'The requested change could not be saved.'),
    });
  }

  private handleError(error: unknown, fallback: string, authError = false): void {
    this.busy = false;
    const message = this.errorMessage(error, fallback);
    if (authError) this.authError = message;
    else this.loadError = message;
    this.changeDetector.markForCheck();
  }

  private errorMessage(error: unknown, fallback: string): string {
    if (typeof error === 'object' && error !== null && 'error' in error) {
      const body = (error as { error?: { message?: unknown; detail?: unknown } }).error;
      if (typeof body?.message === 'string') return body.message;
      if (typeof body?.detail === 'string') return body.detail;
    }
    return fallback;
  }

  private pathForView(view: View): string {
    return `/${view.toLowerCase().replaceAll(' ', '-')}`;
  }

  private viewFromPath(path: string): View {
    const slug = path.replace(/^\/+|\/+$/g, '').toLowerCase();
    return this.navItems.find((item) => item.label.toLowerCase().replaceAll(' ', '-') === slug)?.label ?? 'Overview';
  }
}
