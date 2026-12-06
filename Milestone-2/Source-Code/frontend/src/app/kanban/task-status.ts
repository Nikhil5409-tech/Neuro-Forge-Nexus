import { UserRole } from '../core/auth/auth.models';
import { TaskCard, TaskStatus } from './kanban.models';

export function allowedNextStatuses(task: TaskCard, role: UserRole | undefined): TaskStatus[] {
  if (role === 'PROJECT_MANAGER') {
    if (task.status === 'TO_DO') return ['IN_PROGRESS'];
    if (task.status === 'IN_PROGRESS') return ['TO_DO', 'DONE'];
    if (task.status === 'DONE') return ['IN_PROGRESS'];
  }

  if (role === 'DEVELOPER' && task.assignmentResponseStatus === 'ACCEPTED') {
    if (task.status === 'TO_DO') return ['IN_PROGRESS'];
    if (task.status === 'IN_PROGRESS') return ['TO_DO', 'DONE'];
  }

  return [];
}

export function canTransitionTask(
  task: TaskCard,
  nextStatus: TaskStatus,
  role: UserRole | undefined,
): boolean {
  return allowedNextStatuses(task, role).includes(nextStatus);
}
