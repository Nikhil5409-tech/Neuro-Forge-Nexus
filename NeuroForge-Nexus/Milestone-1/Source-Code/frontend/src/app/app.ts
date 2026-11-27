import { ChangeDetectorRef, Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { ApiService, LoginResponse, NotificationItem, Project, ProjectTask, User } from './api.service';

type Role = 'ADMIN' | 'PROJECT_MANAGER' | 'DEVELOPER' | 'TESTER' | 'DEVOPS_ENGINEER';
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
  projects: Project[] = [];
  tasks: ProjectTask[] = [];
  notifications: NotificationItem[] = [];
  projectQuery = '';
  userQuery = '';
  developerQuery = '';
  showProjectForm = false;
  showTaskForm = false;

  authData = { fullName: '', email: '', password: '', role: 'DEVELOPER' as Exclude<Role, 'ADMIN'>, skills: '' };
  projectData = { name: '', description: '', startDate: '', deadline: '', managerId: '' };
  taskData = { projectId: '', title: '', description: '', assigneeId: '', priority: 'MEDIUM', deadline: '' };

  readonly navigation = [
    { label: 'Overview', icon: '◫', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER'] },
    { label: 'Projects', icon: '▦', roles: ['ADMIN', 'PROJECT_MANAGER'] },
    { label: 'Approvals', icon: '✓', roles: ['ADMIN'] },
    { label: 'Users', icon: '♙', roles: ['ADMIN'] },
    { label: 'Team', icon: '♧', roles: ['ADMIN', 'PROJECT_MANAGER'] },
    { label: 'Tasks', icon: '☷', roles: ['ADMIN', 'PROJECT_MANAGER'] },
    { label: 'My tasks', icon: '↗', roles: ['DEVELOPER'] },
    { label: 'Notifications', icon: '♧', roles: ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER'] },
  ];

  readonly deliverySections = ['Repositories', 'Build status', 'Deployments', 'CI/CD pipelines', 'Monitoring'];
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
    return this.currentUser?.role === 'PROJECT_MANAGER' && this.projects.some((project) => project.acknowledged);
  }

  get assignableProjects(): Project[] {
    return this.projects.filter((project) => project.acknowledged);
  }

  get pendingCount(): number {
    return this.pendingUsers.length;
  }

  get unreadCount(): number {
    return this.notifications.filter((item) => !item.read).length;
  }

  get selectedTaskProject(): Project | undefined {
    return this.projects.find((project) => project.id === this.taskData.projectId);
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
      case 'DEVOPS_ENGINEER': return 'Your workspace is ready. Delivery integrations are on the roadmap.';
      default: return 'A calm, connected view of your work.';
    }
  }

  get stats(): Stat[] {
    const role = this.currentUser?.role;
    if (role === 'ADMIN') {
      return [
        { label: 'Registered users', value: this.users.length, icon: '♙', color: 'stat-violet', trend: 'Workspace' },
        { label: 'Active projects', value: this.projects.filter((project) => project.status !== 'COMPLETED').length, icon: '◫', color: 'stat-blue', trend: 'In progress' },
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

  get filteredProjects(): Project[] {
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
  }

  logout(): void {
    this.api.clearToken();
    this.authenticated = false;
    this.currentUser = null;
    this.users = [];
    this.projects = [];
    this.tasks = [];
    this.notifications = [];
    this.pendingUsers = [];
    this.developers = [];
    this.managers = [];
    this.authData = { fullName: '', email: '', password: '', role: 'DEVELOPER', skills: '' };
    this.activeView = 'Overview';
  }

  openProjectForm(): void {
    this.modalError = '';
    this.projectData = { name: '', description: '', startDate: '', deadline: '', managerId: '' };
    this.showProjectForm = true;
  }

  openTaskForm(): void {
    this.modalError = '';
    this.taskData = { projectId: '', title: '', description: '', assigneeId: '', priority: 'MEDIUM', deadline: '' };
    this.showTaskForm = true;
  }

  closeModals(): void {
    this.showProjectForm = false;
    this.showTaskForm = false;
    this.modalError = '';
  }

  createProject(): void {
    this.busy = true;
    this.modalError = '';
    this.api.createProject(this.projectData).subscribe({
      next: () => {
        this.busy = false;
        this.closeModals();
        this.notice = 'Project created and manager notified.';
        this.changeDetector.markForCheck();
        this.loadWorkspace();
      },
      error: (error: unknown) => {
        this.busy = false;
        this.modalError = this.errorMessage(error, 'Could not create project. Please try again.');
        this.changeDetector.markForCheck();
      },
    });
  }

  createTask(): void {
    this.busy = true;
    this.modalError = '';
    this.api.createTask(this.taskData).subscribe({
      next: () => {
        this.busy = false;
        this.closeModals();
        this.notice = 'Task assigned. The developer has been notified.';
        this.changeDetector.markForCheck();
        this.loadWorkspace();
      },
      error: (error: unknown) => {
        this.busy = false;
        this.modalError = this.errorMessage(error, 'Could not assign this task. Please try again.');
        this.changeDetector.markForCheck();
      },
    });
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

  acknowledgeProject(project: Project): void {
    this.api.acknowledgeProject(project.id).subscribe({
      next: (updated) => {
        this.projects = this.projects.map((item) => item.id === project.id ? updated : item);
        this.notice = `You’ve acknowledged ${project.name}.`;
        this.changeDetector.markForCheck();
      },
      error: (error: unknown) => this.setLoadError(error, 'Could not acknowledge this project.'),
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
    const userRequest = role === 'ADMIN' ? firstValueFrom(this.api.users()) : Promise.resolve([] as User[]);
    const developerRequest = ['ADMIN', 'PROJECT_MANAGER'].includes(role ?? '') ? firstValueFrom(this.api.developers()) : Promise.resolve([] as User[]);
    Promise.all([
      firstValueFrom(this.api.projects()),
      firstValueFrom(this.api.tasks()),
      firstValueFrom(this.api.notifications()),
      userRequest,
      developerRequest,
    ]).then(
      ([projects, tasks, notifications, users, developers]) => {
        if (this.currentUser?.id !== ownerId) return;
        this.projects = projects;
        this.tasks = tasks;
        this.notifications = notifications;
        this.users = users;
        this.pendingUsers = this.users.filter((user) => user.status === 'PENDING');
        this.developers = developers;
        this.managers = this.users.filter((user) => user.role === 'PROJECT_MANAGER' && user.status === 'APPROVED');
        this.changeDetector.markForCheck();
      },
      (error: unknown) => {
        if (this.currentUser?.id === ownerId) {
          this.setLoadError(error, 'Workspace data could not be loaded. Check your connection and try again.');
        }
      },
    );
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
