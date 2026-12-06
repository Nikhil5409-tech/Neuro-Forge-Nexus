import { Routes } from '@angular/router';
import { authGuard } from './core/auth/auth.guard';
import { KanbanBoardComponent } from './kanban/kanban-board.component';
import { LoginComponent } from './login/login.component';

export const appRoutes: Routes = [
  { path: 'login', component: LoginComponent },
  { path: 'kanban', component: KanbanBoardComponent, canActivate: [authGuard] },
  { path: '', pathMatch: 'full', redirectTo: 'kanban' },
  { path: '**', redirectTo: 'kanban' },
];
