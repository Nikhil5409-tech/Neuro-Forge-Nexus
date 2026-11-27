import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthSessionService } from './auth-session.service';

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
}

export interface ProjectTask {
  id: string;
  title: string;
  description: string;
  priority: string;
  status: string;
  deadline: string;
  projectName: string;
  assigneeName?: string;
}

export interface NotificationItem {
  id: string;
  title: string;
  message: string;
  actorName?: string;
  createdAt: string;
  read: boolean;
}

export interface LoginResponse {
  token: string;
  user: User;
}

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly session = inject(AuthSessionService);
  private readonly baseUrl = '/api';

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

  developers(): Observable<User[]> {
    return this.http.get<User[]>(`${this.baseUrl}/developers`);
  }

  projects(): Observable<Project[]> {
    return this.http.get<Project[]>(`${this.baseUrl}/projects`);
  }

  createProject(request: {
    name: string;
    description: string;
    startDate: string;
    deadline: string;
    managerId: string;
  }): Observable<Project> {
    return this.http.post<Project>(`${this.baseUrl}/projects`, request);
  }

  acknowledgeProject(projectId: string): Observable<Project> {
    return this.http.patch<Project>(`${this.baseUrl}/projects/${encodeURIComponent(projectId)}/acknowledge`, {});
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
  }): Observable<ProjectTask> {
    return this.http.post<ProjectTask>(`${this.baseUrl}/tasks`, request);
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
