import { Injectable } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class AuthSessionService {
  private readonly tokenKey = 'neuroforge.access_token';
  private accessToken: string | null;

  constructor() {
    if (typeof localStorage !== 'undefined') {
      localStorage.removeItem(this.tokenKey);
    }
    this.accessToken = typeof sessionStorage === 'undefined' ? null : sessionStorage.getItem(this.tokenKey);
  }

  hasToken(): boolean {
    return this.accessToken !== null;
  }

  getToken(): string | null {
    return this.accessToken;
  }

  setToken(token: string): void {
    this.accessToken = token;
    sessionStorage.setItem(this.tokenKey, token);
  }

  clear(): void {
    this.accessToken = null;
    if (typeof sessionStorage !== 'undefined') {
      sessionStorage.removeItem(this.tokenKey);
    }
  }
}
