export type UserRole =
  | 'ADMIN'
  | 'PROJECT_MANAGER'
  | 'DEVELOPER'
  | 'TESTER'
  | 'DEVOPS_ENGINEER';

export interface AuthUser {
  id: string;
  fullName: string;
  email: string;
  role: UserRole;
  accountStatus: string;
  createdAt: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface AuthResponse {
  token: string;
  user: AuthUser;
}
