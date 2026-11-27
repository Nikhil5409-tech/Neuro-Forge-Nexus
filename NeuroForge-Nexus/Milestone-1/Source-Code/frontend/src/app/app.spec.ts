import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { App } from './app';
import { AuthSessionService } from './auth-session.service';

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

  it('should leave the waiting state and show the dashboard as soon as login succeeds', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const component = fixture.componentInstance;
    const http = TestBed.inject(HttpTestingController);

    component.authData.email = 'admin@example.test';
    component.authData.password = 'secure-password';
    component.submitAuth();

    http.expectOne('/api/auth/login').flush({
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
    http.expectOne('/api/projects').flush([]);
    http.expectOne('/api/tasks').flush([]);
    http.expectOne('/api/notifications').flush([]);
    http.expectOne('/api/admin/users').flush([]);
    http.expectOne('/api/developers').flush([]);

    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('.auth-page')).toBeNull();
    expect(fixture.nativeElement.querySelector('.page-heading h1')?.textContent).toContain('Here’s your workspace.');
    http.verify();
  });
});
