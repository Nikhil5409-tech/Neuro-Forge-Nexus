import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { EMPTY, expand, map, Observable, reduce } from 'rxjs';
import { environment } from '../environments/environment';
import { TaskCard } from './kanban/kanban.models';
import { AuthUser, UserRole } from './core/auth/auth.models';

export interface Project {
  id: string;
  name: string;
  description: string;
  startDate: string;
  expectedEndDate: string;
  status: string;
  managerName: string | null;
  assignmentStatus: string | null;
}

export interface Sprint {
  id: string;
  name: string;
  goal: string | null;
  description: string | null;
  projectId: string;
  projectName: string;
  startDate: string;
  endDate: string;
  status: string;
  totalTasks: number;
  completedTasks: number;
  remainingTasks: number;
  completionPercentage: number;
}

export interface NotificationItem {
  id: string;
  taskId: string | null;
  taskTitle: string | null;
  sprintId: string | null;
  sprintName: string | null;
  actorId: string | null;
  actorName: string | null;
  eventType: string;
  title: string;
  message: string;
  read: boolean;
  createdAt: string;
}

export interface Page<T> {
  content: T[];
  number: number;
  totalPages: number;
  totalElements: number;
}

export interface TaskHistory {
  id: string;
  taskId: string;
  actorName: string;
  eventType: string;
  previousValue: string | null;
  newValue: string | null;
  occurredAt: string;
}

const API = `${environment.apiBaseUrl}/api`;
const PAGE_SIZE = 100;

@Injectable({ providedIn: 'root' })
export class WorkspaceApiService {
  private readonly http = inject(HttpClient);

  projects(): Observable<Project[]> {
    return this.http.get<Project[]>(`${API}/projects`);
  }

  project(id: string): Observable<Project> {
    return this.http.get<Project>(`${API}/projects/${encodeURIComponent(id)}`);
  }

  createProject(request: {
    name: string;
    description: string;
    startDate: string;
    expectedEndDate: string;
    managerId: string;
  }): Observable<Project> {
    return this.http.post<Project>(`${API}/projects`, request);
  }

  updateProject(id: string, request: {
    name: string;
    description: string;
    startDate: string;
    expectedEndDate: string;
  }): Observable<Project> {
    return this.http.put<Project>(`${API}/projects/${encodeURIComponent(id)}`, request);
  }

  deleteProject(id: string): Observable<void> {
    return this.http.delete<void>(`${API}/projects/${encodeURIComponent(id)}`);
  }

  updateProjectStatus(id: string, status: string): Observable<Project> {
    return this.http.patch<Project>(`${API}/projects/${encodeURIComponent(id)}/status`, { status });
  }

  assignProjectManager(id: string, managerId: string): Observable<Project> {
    return this.http.patch<Project>(`${API}/projects/${encodeURIComponent(id)}/manager`, { managerId });
  }

  respondToProject(id: string, decision: 'ACCEPTED' | 'DECLINED'): Observable<Project> {
    return this.http.patch<Project>(`${API}/projects/${encodeURIComponent(id)}/assignment-response`, { decision });
  }

  addProjectMember(id: string, userId: string): Observable<void> {
    return this.http.post<void>(`${API}/projects/${encodeURIComponent(id)}/members`, { userId });
  }

  removeProjectMember(id: string, userId: string): Observable<void> {
    return this.http.delete<void>(`${API}/projects/${encodeURIComponent(id)}/members/${encodeURIComponent(userId)}`);
  }

  adminUsers(): Observable<AuthUser[]> {
    return this.http.get<AuthUser[]>(`${API}/admin/users`);
  }

  updateUserStatus(id: string, status: string, note: string): Observable<void> {
    return this.http.patch<void>(`${API}/admin/users/${encodeURIComponent(id)}/status`, { status, note });
  }

  updateUserRole(id: string, role: UserRole): Observable<void> {
    return this.http.patch<void>(`${API}/admin/users/${encodeURIComponent(id)}/role`, { role });
  }

  allTasks(filters: { projectId?: string; assigneeId?: string; sprintId?: string } = {}): Observable<TaskCard[]> {
    const listPage = (page: number): Observable<Page<TaskCard>> => {
      let params = new HttpParams().set('page', page).set('size', PAGE_SIZE);
      for (const [key, value] of Object.entries(filters)) {
        if (value) params = params.set(key, value);
      }
      return this.http.get<Page<TaskCard>>(`${API}/tasks`, { params });
    };
    return listPage(0).pipe(
      expand((page) => page.number + 1 < page.totalPages ? listPage(page.number + 1) : EMPTY),
      map((page) => page.content),
      reduce((all, tasks) => all.concat(tasks), [] as TaskCard[]),
    );
  }

  createTask(request: {
    title: string;
    description: string;
    projectId: string;
    assigneeId: string;
    priority: string;
    startDate: string;
    dueDate: string;
  }): Observable<TaskCard> {
    return this.http.post<TaskCard>(`${API}/tasks`, request);
  }

  task(id: string): Observable<TaskCard> {
    return this.http.get<TaskCard>(`${API}/tasks/${encodeURIComponent(id)}`);
  }

  updateTask(id: string, request: {
    title: string;
    description: string;
    priority: string;
    startDate: string;
    dueDate: string;
  }): Observable<TaskCard> {
    return this.http.put<TaskCard>(`${API}/tasks/${encodeURIComponent(id)}`, request);
  }

  respondToTask(id: string, decision: 'ACCEPTED' | 'DECLINED'): Observable<TaskCard> {
    return this.http.post<TaskCard>(`${API}/tasks/${encodeURIComponent(id)}/assignment-response`, { decision });
  }

  reassignTask(id: string, assigneeId: string): Observable<TaskCard> {
    return this.http.put<TaskCard>(`${API}/tasks/${encodeURIComponent(id)}/assignee`, { assigneeId });
  }

  taskHistory(id: string): Observable<TaskHistory[]> {
    return this.http.get<TaskHistory[]>(`${API}/tasks/${encodeURIComponent(id)}/history`);
  }

  archiveTask(id: string): Observable<void> {
    return this.http.delete<void>(`${API}/tasks/${encodeURIComponent(id)}`);
  }

  sprints(projectId?: string): Observable<Sprint[]> {
    const listPage = (page: number): Observable<Page<Sprint>> => {
      let params = new HttpParams().set('page', page).set('size', PAGE_SIZE);
      if (projectId) params = params.set('projectId', projectId);
      return this.http.get<Page<Sprint>>(`${API}/sprints`, { params });
    };
    return listPage(0).pipe(
      expand((page) => page.number + 1 < page.totalPages ? listPage(page.number + 1) : EMPTY),
      map((page) => page.content),
      reduce((all, sprints) => all.concat(sprints), [] as Sprint[]),
    );
  }

  sprint(id: string): Observable<Sprint> {
    return this.http.get<Sprint>(`${API}/sprints/${encodeURIComponent(id)}`);
  }

  createSprint(request: {
    projectId: string;
    name: string;
    goal: string;
    description: string;
    startDate: string;
    endDate: string;
  }): Observable<Sprint> {
    return this.http.post<Sprint>(`${API}/sprints`, request);
  }

  updateSprint(id: string, request: {
    name: string;
    goal: string;
    description: string;
    startDate: string;
    endDate: string;
  }): Observable<Sprint> {
    return this.http.put<Sprint>(`${API}/sprints/${encodeURIComponent(id)}`, request);
  }

  archiveSprint(id: string): Observable<void> {
    return this.http.delete<void>(`${API}/sprints/${encodeURIComponent(id)}`);
  }

  sprintTasks(id: string): Observable<TaskCard[]> {
    const listPage = (page: number): Observable<Page<TaskCard>> => this.http.get<Page<TaskCard>>(
      `${API}/sprints/${encodeURIComponent(id)}/tasks`,
      { params: new HttpParams().set('page', page).set('size', PAGE_SIZE) },
    );
    return listPage(0).pipe(
      expand((page) => page.number + 1 < page.totalPages ? listPage(page.number + 1) : EMPTY),
      map((page) => page.content),
      reduce((all, tasks) => all.concat(tasks), [] as TaskCard[]),
    );
  }

  updateSprintStatus(id: string, status: string): Observable<Sprint> {
    return this.http.patch<Sprint>(`${API}/sprints/${encodeURIComponent(id)}/status`, { status });
  }

  sprintProgress(id: string): Observable<{ totalTasks: number; completedTasks: number; remainingTasks: number; completionPercentage: number }> {
    return this.http.get<{ totalTasks: number; completedTasks: number; remainingTasks: number; completionPercentage: number }>(`${API}/sprints/${encodeURIComponent(id)}/progress`);
  }

  addTaskToSprint(sprintId: string, taskId: string): Observable<Sprint> {
    return this.http.post<Sprint>(`${API}/sprints/${encodeURIComponent(sprintId)}/tasks`, { taskId });
  }

  removeTaskFromSprint(sprintId: string, taskId: string): Observable<Sprint> {
    return this.http.delete<Sprint>(`${API}/sprints/${encodeURIComponent(sprintId)}/tasks/${encodeURIComponent(taskId)}`);
  }

  notifications(): Observable<NotificationItem[]> {
    return this.http.get<NotificationItem[]>(`${API}/notifications`);
  }

  markNotificationRead(id: string): Observable<void> {
    return this.http.patch<void>(`${API}/notifications/${encodeURIComponent(id)}/read`, {});
  }
}
