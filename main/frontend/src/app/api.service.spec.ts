import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ApiService } from './api.service';

describe('ApiService workspace endpoints', () => {
  let api: ApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(ApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('loads every page of workspace tasks using the paged task contract', () => {
    let taskIds: string[] = [];
    api.workspaceTasks().subscribe((tasks) => taskIds = tasks.map((task) => task.id));

    http.expectOne((request) =>
      request.url === 'https://neuro-forge-nexus.onrender.com/api/tasks'
      && request.params.get('page') === '0'
      && request.params.get('size') === '100',
    ).flush({
      content: [{ id: 'task-1' }],
      number: 0,
      totalPages: 2,
      totalElements: 2,
    });
    http.expectOne((request) =>
      request.url === 'https://neuro-forge-nexus.onrender.com/api/tasks'
      && request.params.get('page') === '1'
      && request.params.get('size') === '100',
    ).flush({
      content: [{ id: 'task-2' }],
      number: 1,
      totalPages: 2,
      totalElements: 2,
    });

    expect(taskIds).toEqual(['task-1', 'task-2']);
  });

  it('sends workflow transitions to the workspace status route', () => {
    api.changeTaskStatus('task-1', 'DONE').subscribe();

    const request = http.expectOne('https://neuro-forge-nexus.onrender.com/api/tasks/task-1/status');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ status: 'DONE' });
    request.flush({});
  });

  it('uses the project lifecycle and admin role request contracts', () => {
    api.updateProjectStatus('project-1', 'ACTIVE').subscribe();
    const projectRequest = http.expectOne('https://neuro-forge-nexus.onrender.com/api/projects/project-1/status');
    expect(projectRequest.request.method).toBe('PATCH');
    expect(projectRequest.request.body).toEqual({ status: 'ACTIVE' });
    projectRequest.flush({});

    api.updateUserRole('user-1', 'DEVELOPER').subscribe();
    const roleRequest = http.expectOne('https://neuro-forge-nexus.onrender.com/api/admin/users/user-1/role');
    expect(roleRequest.request.method).toBe('PATCH');
    expect(roleRequest.request.body).toEqual({ role: 'DEVELOPER' });
    roleRequest.flush({});
  });

  it('supports real project membership, assignment history, and task history routes', () => {
    api.addProjectMember('project-1', 'developer-1').subscribe();
    const addRequest = http.expectOne('https://neuro-forge-nexus.onrender.com/api/projects/project-1/members');
    expect(addRequest.request.method).toBe('POST');
    expect(addRequest.request.body).toEqual({ userId: 'developer-1' });
    addRequest.flush({});

    api.projectAssignmentHistory('project-1').subscribe();
    http.expectOne('https://neuro-forge-nexus.onrender.com/api/projects/project-1/assignment-history').flush([]);

    api.taskHistory('task-1').subscribe();
    http.expectOne('https://neuro-forge-nexus.onrender.com/api/tasks/task-1/history').flush([]);
  });

  it('uses the test case and execution API contracts', () => {
    api.testCases('project-1').subscribe();
    const casesRequest = http.expectOne((request) =>
      request.url === 'https://neuro-forge-nexus.onrender.com/api/test-cases'
      && request.params.get('projectId') === 'project-1',
    );
    expect(casesRequest.request.method).toBe('GET');
    casesRequest.flush([]);

    api.testExecutions('case-1').subscribe();
    const historyRequest = http.expectOne((request) =>
      request.url === 'https://neuro-forge-nexus.onrender.com/api/test-executions'
      && request.params.get('testCaseId') === 'case-1',
    );
    expect(historyRequest.request.method).toBe('GET');
    historyRequest.flush([]);

    const execution = {
      testCaseId: 'case-1',
      status: 'FAIL',
      actualResult: 'The submit button did not respond.',
      notes: 'Reproduced in Chrome.',
    };
    api.createTestExecution(execution).subscribe();
    const createRequest = http.expectOne('https://neuro-forge-nexus.onrender.com/api/test-executions');
    expect(createRequest.request.method).toBe('POST');
    expect(createRequest.request.body).toEqual(execution);
    createRequest.flush({ id: 'execution-1', ...execution });
  });

  it('uses the bug report list, create, and status contracts', () => {
    api.bugReports('project-1').subscribe();
    const listRequest = http.expectOne((request) =>
      request.url === 'https://neuro-forge-nexus.onrender.com/api/bug-reports'
      && request.params.get('projectId') === 'project-1',
    );
    expect(listRequest.request.method).toBe('GET');
    listRequest.flush([]);

    const bug = {
      testCaseId: 'case-1',
      executionId: 'execution-1',
      title: 'Submit action is unresponsive',
      description: 'The form remains on screen after clicking Submit.',
      severity: 'HIGH',
    };
    api.createBugReport(bug).subscribe();
    const createRequest = http.expectOne('https://neuro-forge-nexus.onrender.com/api/bug-reports');
    expect(createRequest.request.method).toBe('POST');
    expect(createRequest.request.body).toEqual(bug);
    createRequest.flush({ id: 'bug-1', ...bug });

    api.updateBugReportStatus('bug-1', 'FIXED').subscribe();
    const statusRequest = http.expectOne('https://neuro-forge-nexus.onrender.com/api/bug-reports/bug-1/status');
    expect(statusRequest.request.method).toBe('PATCH');
    expect(statusRequest.request.body).toEqual({ status: 'FIXED' });
    statusRequest.flush({ id: 'bug-1', ...bug, status: 'FIXED' });
  });
});
