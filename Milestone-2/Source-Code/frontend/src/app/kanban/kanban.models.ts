export const TASK_STATUSES = ['TO_DO', 'IN_PROGRESS', 'DONE'] as const;
export type TaskStatus = (typeof TASK_STATUSES)[number];

export const TASK_PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'] as const;
export type TaskPriority = (typeof TASK_PRIORITIES)[number];

export interface ProjectOption {
  id: string;
  name: string;
  status: string;
}

export interface SprintOption {
  id: string;
  name: string;
  status: string;
}

export interface TaskCard {
  id: string;
  title: string;
  description: string;
  projectId: string;
  projectName: string;
  sprintId: string | null;
  sprintName: string | null;
  assigneeId: string;
  assigneeName: string;
  priority: TaskPriority;
  status: TaskStatus;
  assignmentResponseStatus: 'PENDING' | 'ACCEPTED' | 'DECLINED';
  startDate: string;
  dueDate: string;
}

export interface TaskPage {
  content: TaskCard[];
  number: number;
  totalPages: number;
  totalElements: number;
}

export interface TaskFilters {
  projectId: string;
  sprintId?: string;
  assigneeId?: string;
  priority?: TaskPriority;
  status?: TaskStatus;
  search?: string;
}

export interface DeveloperOption {
  id: string;
  name: string;
}

export interface BoardColumn {
  status: TaskStatus;
  label: string;
  tasks: TaskCard[];
  count: number;
}

