import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { EMPTY, expand, map, Observable, reduce } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  ProjectOption,
  SprintOption,
  TaskCard,
  TaskFilters,
  TaskPage,
  TaskStatus,
} from './kanban.models';

interface SprintPage {
  content: SprintOption[];
  number: number;
  totalPages: number;
}

@Injectable({ providedIn: 'root' })
export class KanbanApiService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = environment.apiBaseUrl;
  private readonly pageSize = 100;

  listProjects(): Observable<ProjectOption[]> {
    return this.http.get<ProjectOption[]>(`${this.apiUrl}/api/projects`);
  }

  listTasks(filters: TaskFilters, page = 0): Observable<TaskPage> {
    let params = new HttpParams()
      .set('page', page)
      .set('size', this.pageSize);
    params = this.addOptionalParam(params, 'projectId', filters.projectId);
    params = this.addOptionalParam(params, 'sprintId', filters.sprintId);
    params = this.addOptionalParam(params, 'assigneeId', filters.assigneeId);
    params = this.addOptionalParam(params, 'priority', filters.priority);
    params = this.addOptionalParam(params, 'status', filters.status);
    params = this.addOptionalParam(params, 'search', filters.search?.trim());

    return this.http.get<TaskPage>(`${this.apiUrl}/api/tasks`, { params });
  }

  listAllTasks(filters: TaskFilters): Observable<TaskCard[]> {
    return this.listTasks(filters).pipe(
      expand((page) => page.number + 1 < page.totalPages
        ? this.listTasks(filters, page.number + 1)
        : EMPTY),
      map((page) => page.content),
      reduce((allTasks, tasks) => allTasks.concat(tasks), [] as TaskCard[]),
    );
  }

  listAllProjectSprints(projectId: string): Observable<SprintOption[]> {
    const listPage = (page: number): Observable<SprintPage> => this.http.get<SprintPage>(
      `${this.apiUrl}/api/sprints`,
      { params: new HttpParams().set('projectId', projectId).set('page', page).set('size', this.pageSize) },
    );

    return listPage(0).pipe(
      expand((page) => page.number + 1 < page.totalPages
        ? listPage(page.number + 1)
        : EMPTY),
      map((page) => page.content),
      reduce((allSprints, sprints) => allSprints.concat(sprints), [] as SprintOption[]),
    );
  }

  changeTaskStatus(taskId: string, status: TaskStatus): Observable<TaskCard> {
    return this.http.patch<TaskCard>(
      `${this.apiUrl}/api/tasks/${encodeURIComponent(taskId)}/status`,
      { status },
    );
  }

  private addOptionalParam(
    params: HttpParams,
    name: string,
    value: string | undefined,
  ): HttpParams {
    return value ? params.set(name, value) : params;
  }
}
