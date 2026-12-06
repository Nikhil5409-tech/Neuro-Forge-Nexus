import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../environments/environment';
import { WorkspaceApiService } from './workspace-api.service';

describe('WorkspaceApiService', () => {
  let service: WorkspaceApiService;
  let httpTesting: HttpTestingController;
  const apiUrl = `${environment.apiBaseUrl}/api`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        WorkspaceApiService,
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    service = TestBed.inject(WorkspaceApiService);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTesting.verify());

  it('creates projects with the backend expectedEndDate field', () => {
    const body = {
      name: 'Release workspace',
      description: 'Coordinate the release',
      startDate: '2026-12-01',
      expectedEndDate: '2027-01-15',
      managerId: 'manager-1',
    };

    service.createProject(body).subscribe();
    const request = httpTesting.expectOne(`${apiUrl}/projects`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(body);
    expect(request.request.body.deadline).toBeUndefined();
    request.flush({});
  });

  it('creates tasks with separate startDate and dueDate fields', () => {
    const body = {
      title: 'Build dashboard',
      description: 'Implement the release dashboard',
      projectId: 'project-1',
      assigneeId: 'developer-1',
      priority: 'HIGH',
      startDate: '2026-12-02',
      dueDate: '2026-12-12',
    };

    service.createTask(body).subscribe();
    const request = httpTesting.expectOne(`${apiUrl}/tasks`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(body);
    expect(request.request.body.deadline).toBeUndefined();
    request.flush({});
  });

  it('uses the paginated sprint collection endpoint and project filter', () => {
    service.sprints('project-1').subscribe();
    const request = httpTesting.expectOne(
      (candidate) => candidate.url === `${apiUrl}/sprints`
        && candidate.params.get('projectId') === 'project-1'
        && candidate.params.get('page') === '0',
    );
    expect(request.request.method).toBe('GET');
    request.flush({ content: [], number: 0, totalPages: 0, totalElements: 0 });
  });

  it('sends assignment decisions to the dedicated task response endpoint', () => {
    service.respondToTask('task-1', 'ACCEPTED').subscribe();
    const request = httpTesting.expectOne(`${apiUrl}/tasks/task-1/assignment-response`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ decision: 'ACCEPTED' });
    request.flush({});
  });

  it('sends admin status notes and supports only individual notification reads', () => {
    service.updateUserStatus('user-1', 'SUSPENDED', 'Policy review').subscribe();
    const accountRequest = httpTesting.expectOne(`${apiUrl}/admin/users/user-1/status`);
    expect(accountRequest.request.method).toBe('PATCH');
    expect(accountRequest.request.body).toEqual({ status: 'SUSPENDED', note: 'Policy review' });
    accountRequest.flush({});

    service.markNotificationRead('notification-1').subscribe();
    const notificationRequest = httpTesting.expectOne(`${apiUrl}/notifications/notification-1/read`);
    expect(notificationRequest.request.method).toBe('PATCH');
    notificationRequest.flush(null);
  });
});
