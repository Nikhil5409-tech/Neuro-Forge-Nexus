import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { KanbanApiService } from './kanban-api.service';

describe('KanbanApiService', () => {
  let service: KanbanApiService;
  let httpTesting: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        KanbanApiService,
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    service = TestBed.inject(KanbanApiService);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTesting.verify());

  it('sends combined project, sprint, assignee, priority, status, and search filters', () => {
    service.listTasks({
      projectId: 'project-1',
      sprintId: 'sprint-1',
      assigneeId: 'developer-1',
      priority: 'HIGH',
      status: 'IN_PROGRESS',
      search: 'release',
    }).subscribe();

    const request = httpTesting.expectOne(
      (candidate) => candidate.url.endsWith('/api/tasks'),
    );
    expect(request.request.params.get('projectId')).toBe('project-1');
    expect(request.request.params.get('sprintId')).toBe('sprint-1');
    expect(request.request.params.get('assigneeId')).toBe('developer-1');
    expect(request.request.params.get('priority')).toBe('HIGH');
    expect(request.request.params.get('status')).toBe('IN_PROGRESS');
    expect(request.request.params.get('search')).toBe('release');
    request.flush({ content: [], number: 0, totalPages: 0, totalElements: 0 });
  });

  it('loads every task page before returning the board tasks', () => {
    const firstTask = { id: 'task-1', status: 'TO_DO' };
    const secondTask = { id: 'task-2', status: 'DONE' };
    let taskCount = 0;

    service.listAllTasks({ projectId: 'project-1' }).subscribe((tasks) => {
      taskCount = tasks.length;
    });

    const firstPage = httpTesting.expectOne(
      (candidate) => candidate.url.endsWith('/api/tasks')
        && candidate.params.get('page') === '0',
    );
    firstPage.flush({
      content: [firstTask],
      number: 0,
      totalPages: 2,
      totalElements: 2,
    });

    const secondPage = httpTesting.expectOne(
      (candidate) => candidate.url.endsWith('/api/tasks')
        && candidate.params.get('page') === '1',
    );
    secondPage.flush({
      content: [secondTask],
      number: 1,
      totalPages: 2,
      totalElements: 2,
    });
    expect(taskCount).toBe(2);
  });

  it('uses the existing backend status endpoint without changing assignment response', () => {
    service.changeTaskStatus('task-1', 'DONE').subscribe();

    const request = httpTesting.expectOne((candidate) =>
      candidate.url.endsWith('/api/tasks/task-1/status'),
    );
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ status: 'DONE' });
    request.flush({ id: 'task-1', status: 'DONE' });
  });
});
