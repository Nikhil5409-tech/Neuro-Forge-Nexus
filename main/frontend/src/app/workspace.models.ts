import type { Project, TaskPriority } from './api.service';

export type WorkspaceRole = 'ADMIN' | 'PROJECT_MANAGER' | 'DEVELOPER' | 'TESTER' | 'DEVOPS_ENGINEER';
export type ProjectWorkspaceStatus = 'PLANNED' | 'ACTIVE' | 'COMPLETED';
export type ProjectAssignmentStatus = 'ASSIGNED' | 'ACCEPTED' | 'DECLINED';
export type WorkflowTaskStatus = 'TO_DO' | 'IN_PROGRESS' | 'DONE';
export type AssignmentResponseStatus = 'PENDING' | 'ACCEPTED' | 'DECLINED';
export type SprintStatus = 'PLANNED' | 'ACTIVE' | 'COMPLETED';

export interface WorkspaceProject extends Project {
  expectedEndDate?: string;
  assignmentStatus?: ProjectAssignmentStatus | null;
  workspaceStatus?: ProjectWorkspaceStatus;
  ciProvisioningStatus?: 'NOT_CONFIGURED' | 'PENDING' | 'CONFIGURED' | 'FAILED';
  ciProvisioningError?: string | null;
}

export interface WorkspaceTask {
  id: string;
  title: string;
  description: string;
  projectId: string;
  projectName: string;
  sprintId: string | null;
  sprintName: string | null;
  assigneeId: string;
  assigneeName: string;
  createdById: string;
  createdByName: string;
  priority: TaskPriority;
  storyPoints: number;
  status: WorkflowTaskStatus;
  assignmentResponseStatus: AssignmentResponseStatus;
  startDate: string;
  dueDate: string;
  createdAt: string;
  updatedAt: string;
}

export interface Page<T> {
  content: T[];
  number: number;
  totalPages: number;
  totalElements: number;
}

export interface WorkspaceTaskFilters {
  projectId?: string;
  assigneeId?: string;
  priority?: TaskPriority;
  status?: WorkflowTaskStatus;
  assignmentResponseStatus?: AssignmentResponseStatus;
  search?: string;
  sprintId?: string;
}

export interface TaskHistory {
  id: string;
  taskId: string;
  actorId: string | null;
  actorName: string | null;
  eventType: string;
  previousValue: string | null;
  newValue: string | null;
  details: string | null;
  description: string | null;
  occurredAt: string;
}

export interface Sprint {
  id: string;
  name: string;
  goal: string | null;
  description: string | null;
  projectId: string;
  projectName: string;
  startDate: string;
  endDate: string;
  status: SprintStatus;
  totalTasks: number;
  completedTasks: number;
  remainingTasks: number;
  completionPercentage: number;
  createdAt: string;
  updatedAt: string;
}

export interface SprintProgress {
  sprintId: string;
  totalTasks: number;
  completedTasks: number;
  remainingTasks: number;
  completionPercentage: number;
}

export interface ProjectMember {
  userId: string;
  fullName: string;
  email: string;
  addedAt: string;
  addedByName: string;
}

export interface ProjectDevOpsAssignment {
  userId: string;
  fullName: string;
  email: string;
  assignedAt: string;
  assignedByName: string;
}

export interface ProjectTesterAssignment {
  userId: string;
  fullName: string;
  email: string;
  assignedAt: string;
  assignedByName: string;
}

export interface ProjectAssignmentHistory {
  id: string;
  previousManagerName: string | null;
  newManagerName: string;
  changedByName: string;
  changedAt: string;
  assignedByName: string;
  occurredAt: string;
}

export type TestCasePriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export interface TestCase {
  id: string;
  projectId: string;
  projectName: string;
  taskId: string | null;
  taskTitle: string | null;
  assignedDeveloperId: string | null;
  assignedDeveloperName: string | null;
  title: string;
  description: string;
  preconditions: string | null;
  testSteps: string;
  expectedResult: string;
  priority: TestCasePriority;
  createdById: string;
  createdByName: string;
  createdAt: string;
  updatedAt: string;
}

export interface TestCaseTaskOption {
  id: string;
  title: string;
  description: string;
  developerId: string;
  developerName: string;
}

export type TestExecutionStatus = 'PASS' | 'FAIL' | 'BLOCKED';
export interface TestExecution {
  id: string; testCaseId: string; testCaseTitle: string; executedById: string;
  executedByName: string; status: TestExecutionStatus; actualResult: string;
  notes: string | null; executedAt: string;
}
export type BugReportSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type BugReportStatus = 'OPEN' | 'IN_PROGRESS' | 'FIXED' | 'VERIFIED' | 'REOPENED' | 'CLOSED';
export type BuildStatus = 'RUNNING' | 'SUCCESS' | 'FAILURE' | 'CANCELLED';
export interface BuildRecord {
  id: string;
  workflowName: string;
  repository: string;
  branch: string;
  commitSha: string;
  runId: number;
  runAttempt: number;
  triggerEvent: string;
  status: BuildStatus;
  runUrl: string | null;
  startedAt: string;
  completedAt: string | null;
  errorSummary: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface BugReport {
  id: string; projectId: string; projectName: string; testCaseId: string; testCaseTitle: string;
  executionId: string; reportedById: string; reportedByName: string; assignedDeveloperId: string | null;
  assignedDeveloperName: string | null; title: string; description: string; severity: BugReportSeverity;
  status: BugReportStatus; createdAt: string; updatedAt: string; resolvedAt: string | null;
}
