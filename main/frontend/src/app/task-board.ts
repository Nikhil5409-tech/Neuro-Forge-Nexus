import { WorkflowTaskStatus, WorkspaceRole, WorkspaceTask } from './workspace.models';

export interface TaskBoardColumn {
  status: WorkflowTaskStatus;
  label: string;
  tasks: WorkspaceTask[];
}

export const TASK_BOARD_COLUMNS: ReadonlyArray<Pick<TaskBoardColumn, 'status' | 'label'>> = [
  { status: 'TO_DO', label: 'To do' },
  { status: 'IN_PROGRESS', label: 'In progress' },
  { status: 'DONE', label: 'Done' },
];

export function groupTasksByStatus(tasks: readonly WorkspaceTask[]): TaskBoardColumn[] {
  return TASK_BOARD_COLUMNS.map((column) => ({
    ...column,
    tasks: tasks.filter((task) => task.status === column.status),
  }));
}

export function allowedNextStatuses(task: WorkspaceTask, role: WorkspaceRole | undefined): WorkflowTaskStatus[] {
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
  task: WorkspaceTask,
  nextStatus: WorkflowTaskStatus,
  role: WorkspaceRole | undefined,
): boolean {
  return allowedNextStatuses(task, role).includes(nextStatus);
}
