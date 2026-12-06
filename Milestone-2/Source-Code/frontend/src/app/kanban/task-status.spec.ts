import { TaskCard } from './kanban.models';
import { allowedNextStatuses, canTransitionTask } from './task-status';

const task: TaskCard = {
  id: 'task-1',
  title: 'Build board',
  description: 'Implement the board',
  projectId: 'project-1',
  projectName: 'Nexus',
  sprintId: null,
  sprintName: null,
  assigneeId: 'developer-1',
  assigneeName: 'Developer One',
  priority: 'HIGH',
  status: 'TO_DO',
  assignmentResponseStatus: 'PENDING',
  startDate: '2026-01-01',
  dueDate: '2026-01-10',
};

describe('task status transitions', () => {
  it('does not allow a developer to move a task before accepting its assignment', () => {
    expect(allowedNextStatuses(task, 'DEVELOPER')).toEqual([]);
  });

  it('allows accepted developers to use only server-supported transitions', () => {
    const acceptedTask = { ...task, assignmentResponseStatus: 'ACCEPTED' as const };

    expect(canTransitionTask(acceptedTask, 'IN_PROGRESS', 'DEVELOPER')).toBe(true);
    expect(canTransitionTask(acceptedTask, 'DONE', 'DEVELOPER')).toBe(false);
  });

  it('allows project managers to reopen a completed task', () => {
    const completedTask = { ...task, status: 'DONE' as const };

    expect(canTransitionTask(completedTask, 'IN_PROGRESS', 'PROJECT_MANAGER')).toBe(true);
    expect(canTransitionTask(completedTask, 'IN_PROGRESS', 'DEVELOPER')).toBe(false);
  });
});
