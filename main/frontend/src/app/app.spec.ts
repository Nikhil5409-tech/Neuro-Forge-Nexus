
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { App } from './app';
import { AuthSessionService } from './auth-session.service';
import { Sprint, WorkspaceTask } from './workspace.models';

function findNavigationButton(fixture: ComponentFixture<App>, label: string): HTMLButtonElement | undefined {
  return (Array.from(fixture.nativeElement.querySelectorAll('.nav-item')) as HTMLButtonElement[])
    .find((button) => button.querySelector('.nav-icon')?.nextElementSibling?.textContent?.trim() === label);
}

async function clickNavigation(fixture: ComponentFixture<App>, label: string): Promise<void> {
  fixture.detectChanges();
  await fixture.whenStable();
  fixture.detectChanges();
  const button = findNavigationButton(fixture, label);
  expect(button).toBeDefined();
  button?.click();
  fixture.detectChanges();
  await fixture.whenStable();
  fixture.detectChanges();
}

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    TestBed.inject(AuthSessionService).clear();
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('should render the sign-in experience without a session', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;

    expect(compiled.querySelector('.auth-heading h2')?.textContent).toContain('Good to see you.');
    expect(compiled.querySelector('input[type="email"]')).toBeTruthy();
  });

  it('should retain the authenticated session for a page refresh', () => {
    const session = TestBed.inject(AuthSessionService);
    session.setToken('test-token');

    const restoredSession = new AuthSessionService();

    expect(restoredSession.hasToken()).toBe(true);
    session.clear();
  });

  it('shows unread project and task notification counts beside the relevant navigation items', async () => {
    const fixture = TestBed.createComponent(App);
    const component = fixture.componentInstance;
    component.authenticated = true;
    component.currentUser = {
      id: 'manager-id',
      fullName: 'Project Manager',
      email: 'manager@example.test',
      role: 'PROJECT_MANAGER',
      status: 'APPROVED',
      skills: [],
      createdAt: new Date().toISOString(),
    };
    component.notifications = [
      {
        id: 'project-notification-1',
        title: 'Project assigned',
        message: 'A project was assigned to you.',
        eventType: 'PROJECT_ASSIGNED',
        createdAt: new Date().toISOString(),
        read: false,
      },
      {
        id: 'task-notification-1',
        title: 'Task assigned',
        message: 'A task was assigned to your team.',
        taskId: 'task-1',
        createdAt: new Date().toISOString(),
        read: false,
      },
      {
        id: 'read-task-notification',
        title: 'Task updated',
        message: 'A task was updated.',
        taskId: 'task-2',
        createdAt: new Date().toISOString(),
        read: true,
      },
    ];

    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const projectCount = fixture.nativeElement.querySelector(
      '[aria-label="1 unread project notifications"]'
    ) as HTMLElement | null;
    const taskCount = fixture.nativeElement.querySelector(
      '[aria-label="1 unread task notifications"]'
    ) as HTMLElement | null;

    expect(projectCount?.textContent?.trim()).toBe('1');
    expect(projectCount?.closest('button.nav-item')?.textContent).toContain('Projects');
    expect(taskCount?.textContent?.trim()).toBe('1');
    expect(taskCount?.closest('button.nav-item')?.textContent).toContain('Tasks');

    const developerFixture = TestBed.createComponent(App);
    const developerComponent = developerFixture.componentInstance;
    developerComponent.authenticated = true;
    developerComponent.currentUser = {
      id: 'developer-id',
      fullName: 'Dev One',
      email: 'developer@example.test',
      role: 'DEVELOPER',
      status: 'APPROVED',
      skills: [],
      createdAt: new Date().toISOString(),
    };
    developerComponent.notifications = component.notifications;
    developerFixture.detectChanges();
    await developerFixture.whenStable();
    developerFixture.detectChanges();

    const developerTaskCount = developerFixture.nativeElement.querySelector(
      '[aria-label="1 unread task notifications"]'
    ) as HTMLElement | null;
    expect(developerTaskCount?.textContent?.trim()).toBe('1');
    expect(developerTaskCount?.closest('button.nav-item')?.textContent).toContain('My tasks');
  });

  it('keeps task and sprint controls read-only for Admin', async () => {
    const fixture = TestBed.createComponent(App);
    const component = fixture.componentInstance;
    const http = TestBed.inject(HttpTestingController);
    const admin = {
      id: 'admin-id',
      fullName: 'Workspace Admin',
      email: 'admin@example.test',
      role: 'ADMIN' as const,
      status: 'APPROVED' as const,
      skills: [],
      createdAt: new Date().toISOString(),
    };
    const task: WorkspaceTask = {
      id: 'task-1',
      title: 'Review task controls',
      description: 'Verify the read-only task row.',
      projectId: 'project-1',
      projectName: 'Nexus',
      sprintId: null,
      sprintName: null,
      assigneeId: 'developer-id',
      assigneeName: 'Dev One',
      createdById: 'manager-id',
      createdByName: 'Project Manager',
      priority: 'HIGH',
      storyPoints: 5,
      status: 'TO_DO',
      assignmentResponseStatus: 'ACCEPTED',
      startDate: '2026-12-01',
      dueDate: '2026-12-10',
      createdAt: '2026-12-01T10:00:00Z',
      updatedAt: '2026-12-01T10:00:00Z',
    };
    const sprint: Sprint = {
      id: 'sprint-1',
      name: 'Sprint One',
      goal: 'Read-only progress',
      description: null,
      projectId: 'project-1',
      projectName: 'Nexus',
      startDate: '2026-12-01',
      endDate: '2026-12-10',
      status: 'ACTIVE',
      totalTasks: 0,
      completedTasks: 0,
      remainingTasks: 0,
      completionPercentage: 0,
      createdAt: '2026-12-01T10:00:00Z',
      updatedAt: '2026-12-01T10:00:00Z',
    };

    component.authenticated = true;
    component.currentUser = admin;
    component.workspaceTasks = [task];
    component.developers = [{
      id: 'developer-id',
      fullName: 'Dev One',
      email: 'developer@example.test',
      role: 'DEVELOPER',
      status: 'APPROVED',
      skills: ['Java', 'Angular'],
      createdAt: '2026-12-01T10:00:00Z',
    }];
    component.projects = [{
      id: 'project-1',
      name: 'Nexus',
      description: 'Integrated workspace',
      startDate: '2026-12-01',
      deadline: '2026-12-10',
      expectedEndDate: '2026-12-10',
      status: 'ACKNOWLEDGED',
      progress: 0,
      acknowledged: true,
      assignmentStatus: 'ACCEPTED',
      workspaceStatus: 'ACTIVE',
    }];
    component.sprints = [sprint];
    await clickNavigation(fixture, 'Tasks');

    expect(component.canCreateWorkspaceTask).toBe(false);
    expect(fixture.nativeElement.textContent).toContain(task.title);
    expect(fixture.nativeElement.querySelector('.task-table-title')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('.page-heading button.button-primary')).toBeNull();
    expect(fixture.nativeElement.querySelector('tr .row-actions')?.textContent)
      .toContain('History');
    expect(fixture.nativeElement.querySelector('tr .row-actions')?.textContent)
      .not.toContain('Edit');

    await clickNavigation(fixture, 'Sprints');

    const sprintChoice = fixture.nativeElement.querySelector('.sprint-choice') as HTMLButtonElement | null;
    expect(sprintChoice).not.toBeNull();
    sprintChoice?.click();
    http.expectOne('https://neuro-forge-nexus.onrender.com/api/sprints/sprint-1').flush(sprint);
    http.expectOne('https://neuro-forge-nexus.onrender.com/api/sprints/sprint-1/progress').flush({
      sprintId: sprint.id,
      totalTasks: 0,
      completedTasks: 0,
      remainingTasks: 0,
      completionPercentage: 0,
    });
    http.expectOne(
      (request) => request.url === 'https://neuro-forge-nexus.onrender.com/api/sprints/sprint-1/tasks' && request.params.get('page') === '0'
    ).flush({ content: [], number: 0, totalPages: 0, totalElements: 0 });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.sprint-detail h2')?.textContent).toContain(sprint.name);
    expect(fixture.nativeElement.querySelector('.sprint-detail .row-actions select')).toBeNull();
    expect(fixture.nativeElement.querySelector('.sprint-detail .row-actions button')).toBeNull();
    expect(fixture.nativeElement.querySelector('.sprint-add-task')).toBeNull();
    http.verify();
  });

  it('loads assigned project sprints and exposes task and sprint controls to Project Managers', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    const component = fixture.componentInstance;
    const http = TestBed.inject(HttpTestingController);
    const project = {
      id: 'project-1',
      name: 'Nexus',
      description: 'Integrated workspace',
      startDate: '2026-12-01',
      deadline: '2026-12-10',
      expectedEndDate: '2026-12-10',
      status: 'ACKNOWLEDGED',
      progress: 0,
      acknowledged: true,
      assignmentStatus: 'ACCEPTED',
      workspaceStatus: 'ACTIVE',
    };
    const task: WorkspaceTask = {
      id: 'task-1',
      title: 'Review task controls',
      description: 'Verify the read-only task row.',
      projectId: project.id,
      projectName: project.name,
      sprintId: 'sprint-1',
      sprintName: 'Sprint One',
      assigneeId: 'developer-id',
      assigneeName: 'Dev One',
      createdById: 'manager-id',
      createdByName: 'Project Manager',
      priority: 'HIGH',
      storyPoints: 5,
      status: 'TO_DO',
      assignmentResponseStatus: 'ACCEPTED',
      startDate: '2026-12-01',
      dueDate: '2026-12-10',
      createdAt: '2026-12-01T10:00:00Z',
      updatedAt: '2026-12-01T10:00:00Z',
    };
    const unassignedTask: WorkspaceTask = {
      ...task,
      id: 'task-2',
      title: 'Unassigned sprint candidate',
      description: 'This task is available to add to the sprint.',
      sprintId: null,
      sprintName: null,
    };
    const sprint: Sprint = {
      id: 'sprint-1',
      name: 'Sprint One',
      goal: 'Read-only progress',
      description: null,
      projectId: project.id,
      projectName: project.name,
      startDate: '2026-12-01',
      endDate: '2026-12-10',
      status: 'ACTIVE',
      totalTasks: 1,
      completedTasks: 0,
      remainingTasks: 1,
      completionPercentage: 0,
      createdAt: '2026-12-01T10:00:00Z',
      updatedAt: '2026-12-01T10:00:00Z',
    };

    component.authData.email = 'manager@example.test';
    component.authData.password = 'secure-password';
    component.submitAuth();

    http.expectOne('https://neuro-forge-nexus.onrender.com/api/auth/login').flush({
      token: 'manager-token',
      user: {
        id: 'manager-id',
        fullName: 'Project Manager',
        email: 'manager@example.test',
        role: 'PROJECT_MANAGER',
        status: 'APPROVED',
        skills: [],
        createdAt: '2026-12-01T10:00:00Z',
      },
    });

    http.expectOne('https://neuro-forge-nexus.onrender.com/api/projects').flush([project]);
    http.expectOne('https://neuro-forge-nexus.onrender.com/api/tasks').flush([]);
    http.expectOne(
      (request) => request.url === 'https://neuro-forge-nexus.onrender.com/api/tasks' && request.params.get('page') === '0'
    ).flush({ content: [task, unassignedTask], number: 0, totalPages: 1, totalElements: 2 });
    http.expectOne(
      (request) => request.url === 'https://neuro-forge-nexus.onrender.com/api/sprints' && request.params.get('page') === '0'
    ).flush({ content: [sprint], number: 0, totalPages: 1, totalElements: 1 });
    http.expectOne('https://neuro-forge-nexus.onrender.com/api/notifications').flush([]);
    http.expectOne('https://neuro-forge-nexus.onrender.com/api/developers').flush([{
      id: task.assigneeId,
      fullName: task.assigneeName,
      email: 'developer@example.test',
      role: 'DEVELOPER',
      status: 'APPROVED',
      skills: ['Java', 'Angular'],
      createdAt: task.createdAt,
    }]);

    http.expectOne('https://neuro-forge-nexus.onrender.com/api/sprints/sprint-1').flush(sprint);
    http.expectOne('https://neuro-forge-nexus.onrender.com/api/sprints/sprint-1/progress').flush({
      sprintId: sprint.id,
      totalTasks: 1,
      completedTasks: 0,
      remainingTasks: 1,
      completionPercentage: 0,
    });
    http.expectOne(
      (request) => request.url === 'https://neuro-forge-nexus.onrender.com/api/sprints/sprint-1/tasks' && request.params.get('page') === '0'
    ).flush({ content: [task], number: 0, totalPages: 1, totalElements: 1 });

    await fixture.whenStable();
    fixture.detectChanges();

    await clickNavigation(fixture, 'Tasks');
    expect(fixture.nativeElement.querySelector('.page-heading button.button-primary')?.textContent)
      .toContain('Assign task');
    expect(fixture.nativeElement.querySelector('tr .row-actions')?.textContent).toContain('Edit');
    expect(fixture.nativeElement.querySelector('tr select[aria-label="Reassign task"] option')?.textContent)
      .toContain('Java, Angular');

    await clickNavigation(fixture, 'Sprints');
    expect(fixture.nativeElement.querySelector('.sprint-choice')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('.sprint-detail h2')?.textContent).toContain(sprint.name);
    expect(fixture.nativeElement.querySelector('.sprint-detail .row-actions select')).toBeTruthy();
    const availableOptionElements: NodeListOf<HTMLOptionElement> =
      (fixture.nativeElement as HTMLElement).querySelectorAll('.sprint-add-task select option');
    const availableOptions = Array.from(
      availableOptionElements,
      (option: HTMLOptionElement) => option.textContent?.trim() ?? ''
    );
    expect(availableOptions.some((option) => option.includes(unassignedTask.title))).toBe(true);
    expect(availableOptions.some((option) => option.includes(task.title))).toBe(false);
    expect(fixture.nativeElement.querySelector('.sprint-detail .task-list')?.textContent)
      .toContain(task.title);
    http.verify();
  });

  it('should leave the waiting state and show the dashboard as soon as login succeeds', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    const component = fixture.componentInstance;
    const http = TestBed.inject(HttpTestingController);

    component.authData.email = 'admin@example.test';
    component.authData.password = 'secure-password';
    component.submitAuth();

    http.expectOne('https://neuro-forge-nexus.onrender.com/api/auth/login').flush({
      token: 'test-token',
      user: {
        id: 'admin-id',
        fullName: 'Workspace Admin',
        email: 'admin@example.test',
        role: 'ADMIN',
        status: 'APPROVED',
        skills: [],
        createdAt: new Date().toISOString(),
      },
    });

    http.expectOne('https://neuro-forge-nexus.onrender.com/api/projects').flush([]);
    http.expectOne('https://neuro-forge-nexus.onrender.com/api/tasks').flush([]);

    http.expectOne(
      (request) => request.url === 'https://neuro-forge-nexus.onrender.com/api/tasks' && request.params.get('page') === '0'
    ).flush({
      content: [],
      number: 0,
      totalPages: 0,
      totalElements: 0,
    });

    http.expectOne(
      (request) => request.url === 'https://neuro-forge-nexus.onrender.com/api/sprints' && request.params.get('page') === '0'
    ).flush({
      content: [],
      number: 0,
      totalPages: 0,
      totalElements: 0,
    });

    http.expectOne('https://neuro-forge-nexus.onrender.com/api/notifications').flush([]);
    http.expectOne('https://neuro-forge-nexus.onrender.com/api/admin/users').flush([]);
    http.expectOne('https://neuro-forge-nexus.onrender.com/api/developers').flush([]);

    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.auth-page')).toBeNull();
    expect(fixture.nativeElement.querySelector('.page-heading h1')?.textContent)
      .toContain('Here’s your workspace.');

    http.verify();
  });

  it('should render workspace workflow tasks on the role-aware Kanban view', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    const component = fixture.componentInstance;
    const http = TestBed.inject(HttpTestingController);

    component.authData.email = 'developer@example.test';
    component.authData.password = 'secure-password';
    component.submitAuth();

    http.expectOne('https://neuro-forge-nexus.onrender.com/api/auth/login').flush({
      token: 'developer-token',
      user: {
        id: 'developer-id',
        fullName: 'Dev One',
        email: 'developer@example.test',
        role: 'DEVELOPER',
        status: 'APPROVED',
        skills: [],
        createdAt: new Date().toISOString(),
      },
    });

    http.expectOne('https://neuro-forge-nexus.onrender.com/api/projects').flush([]);

    http.expectOne('https://neuro-forge-nexus.onrender.com/api/tasks').flush([{
      id: 'task-1',
      title: 'Build the board',
      description: 'Render real task data',
      priority: 'URGENT',
        storyPoints: 5,
      status: 'ACCEPTED',
      deadline: '2026-12-10',
      projectName: 'Nexus',
      assigneeName: 'Dev One',
    }]);

    http.expectOne(
      (request) => request.url === 'https://neuro-forge-nexus.onrender.com/api/tasks' && request.params.get('page') === '0'
    ).flush({
      content: [{
        id: 'task-1',
        title: 'Build the board',
        description: 'Render real task data',
        projectId: 'project-1',
        projectName: 'Nexus',
        sprintId: null,
        sprintName: null,
        assigneeId: 'developer-id',
        assigneeName: 'Dev One',
        createdById: 'manager-id',
        createdByName: 'Project Manager',
        priority: 'URGENT',
        storyPoints: 5,
        status: 'TO_DO',
        assignmentResponseStatus: 'ACCEPTED',
        startDate: '2026-12-01',
        dueDate: '2026-12-10',
        createdAt: '2026-12-01T10:00:00Z',
        updatedAt: '2026-12-01T10:00:00Z',
      }],
      number: 0,
      totalPages: 1,
      totalElements: 1,
    });

    http.expectOne(
      (request) => request.url === 'https://neuro-forge-nexus.onrender.com/api/sprints' && request.params.get('page') === '0'
    ).flush({
      content: [],
      number: 0,
      totalPages: 0,
      totalElements: 0,
    });

    http.expectOne('https://neuro-forge-nexus.onrender.com/api/notifications').flush([]);

    component.navigate('Kanban');
    fixture.detectChanges();

    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.task-board-card h3')?.textContent)
      .toContain('Build the board');

    expect(fixture.nativeElement.querySelector('.task-board-card-top')?.textContent)
      .toContain('URGENT');
    expect(fixture.nativeElement.querySelector('.task-board-card-top')?.textContent)
      .toContain('5 SP');

    expect(fixture.nativeElement.querySelector('.task-board-card')?.textContent)
      .toContain('Accepted');

    expect(fixture.nativeElement.querySelector('.task-board-actions select')).toBeTruthy();

    expect(component.allowedTaskStatuses(component.workspaceTasks[0]))
      .toEqual(['IN_PROGRESS']);

    http.verify();
  });
  it('shows the dedicated monitoring navigation item to DevOps engineers', () => {
    const fixture = TestBed.createComponent(App);
    const component = fixture.componentInstance;
    component.authenticated = true;
    component.currentUser = {
      id: 'devops-id',
      fullName: 'DevOps Engineer',
      email: 'devops@example.test',
      role: 'DEVOPS_ENGINEER',
      status: 'APPROVED',
      skills: [],
      createdAt: new Date().toISOString(),
    };

    fixture.detectChanges();

    expect(findNavigationButton(fixture, 'Monitoring')).toBeTruthy();
  });

});
