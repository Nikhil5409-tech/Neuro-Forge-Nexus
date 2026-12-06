import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthResponse, AuthUser, LoginRequest } from './auth.models';

const TOKEN_STORAGE_KEY = 'neuroforge-m2-token';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = environment.apiBaseUrl;

  readonly token = signal<string | null>(sessionStorage.getItem(TOKEN_STORAGE_KEY));
  readonly user = signal<AuthUser | null>(null);
  readonly authenticated = computed(() => Boolean(this.token()));

  login(credentials: LoginRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.apiUrl}/api/auth/login`, credentials).pipe(
      tap((response) => {
        sessionStorage.setItem(TOKEN_STORAGE_KEY, response.token);
        this.token.set(response.token);
        this.user.set(response.user);
      }),
    );
  }

  register(request: {
    fullName: string;
    email: string;
    password: string;
    role: string;
  }): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/api/auth/register`, request);
  }

  loadCurrentUser(): Observable<AuthUser> {
    return this.http.get<AuthUser>(`${this.apiUrl}/api/me`).pipe(
      tap((user) => this.user.set(user)),
    );
  }

  clearSession(): void {
    sessionStorage.removeItem(TOKEN_STORAGE_KEY);
    this.token.set(null);
    this.user.set(null);
  }
}
