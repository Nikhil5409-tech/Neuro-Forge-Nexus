import { WorkspaceTask } from './workspace.models';
import { allowedNextStatuses, canTransitionTask, groupTasksByStatus, TASK_BOARD_COLUMNS } from './task-board';

describe('workspace task board', () => {
  const task = (id: string, status: WorkspaceTask['status'], assignmentResponseStatus: WorkspaceTask['assignmentResponseStatus'] = 'ACCEPTED'): WorkspaceTask => ({
    id,
    title: `Task ${id}`,
    description: '',
    projectId: 'project-1',
    projectName: 'Nexus',
    sprintId: null,
    sprintName: null,
    assigneeId: 'developer-1',
    assigneeName: 'Dev One',
    createdById: 'manager-1',
    createdByName: 'PM One',
    priority: 'HIGH',
    storyPoints: 3,
    status,
    assignmentResponseStatus,
    startDate: '2026-12-01',
    dueDate: '2026-12-10',
    createdAt: '2026-12-01T10:00:00Z',
    updatedAt: '2026-12-01T10:00:00Z',
  });

  it('groups all three workspace workflow statuses without losing tasks', () => {
    const tasks = TASK_BOARD_COLUMNS.map((column, index) => task(String(index), column.status));
    const columns = groupTasksByStatus(tasks);

    expect(columns.map(({ status, tasks: items }) => [status, items.length])).toEqual(
      TASK_BOARD_COLUMNS.map(({ status }) => [status, 1]),
    );
    expect(columns.flatMap((column) => column.tasks)).toHaveLength(tasks.length);
  });

  it('allows only server-supported next workflow statuses for the current role', () => {
    expect(allowedNextStatuses(task('a', 'TO_DO'), 'PROJECT_MANAGER')).toEqual(['IN_PROGRESS']);
    expect(allowedNextStatuses(task('b', 'IN_PROGRESS'), 'PROJECT_MANAGER')).toEqual(['TO_DO', 'DONE']);
    expect(allowedNextStatuses(task('c', 'TO_DO', 'PENDING'), 'DEVELOPER')).toEqual([]);
    expect(canTransitionTask(task('d', 'TO_DO'), 'IN_PROGRESS', 'DEVELOPER')).toBe(true);
    expect(canTransitionTask(task('e', 'DONE'), 'TO_DO', 'PROJECT_MANAGER')).toBe(false);
    expect(allowedNextStatuses(task('f', 'TO_DO'), 'ADMIN')).toEqual([]);
  });
});
