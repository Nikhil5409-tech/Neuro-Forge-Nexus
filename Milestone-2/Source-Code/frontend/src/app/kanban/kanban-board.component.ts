import {
  CdkDrag,
  CdkDragDrop,
  CdkDropList,
  CdkDropListGroup,
} from '@angular/cdk/drag-drop';
import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { Subject, catchError, debounceTime, distinctUntilChanged, finalize, forkJoin, map, merge, of, startWith, switchMap, tap } from 'rxjs';
import { AuthService } from '../core/auth/auth.service';
import { KanbanApiService } from './kanban-api.service';
import {
  BoardColumn,
  DeveloperOption,
  ProjectOption,
  TASK_PRIORITIES,
  TASK_STATUSES,
  TaskCard,
  TaskFilters,
  TaskPriority,
  TaskStatus,
  SprintOption,
} from './kanban.models';
import { allowedNextStatuses, canTransitionTask } from './task-status';

interface KanbanFilterValue {
  projectId: string;
  sprintId: string;
  assigneeId: string;
  priority: TaskPriority | '';
  status: TaskStatus | '';
  search: string;
}

const STATUS_LABELS: Record<TaskStatus, string> = {
  TO_DO: 'To do',
  IN_PROGRESS: 'In progress',
  DONE: 'Done',
};

function emptyColumns(): BoardColumn[] {
  return TASK_STATUSES.map((status) => ({
    status,
    label: STATUS_LABELS[status],
    tasks: [],
    count: 0,
  }));
}

function apiErrorMessage(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse) {
    const body: unknown = error.error;
    if (typeof body === 'object' && body !== null && 'message' in body) {
      const message = body.message;
      if (typeof message === 'string') return message;
    }
    if (error.status === 0) return 'The backend could not be reached. Check the API connection and try again.';
  }
  return fallback;
}

function isTaskCard(value: unknown): value is TaskCard {
  if (typeof value !== 'object' || value === null) return false;
  return 'id' in value
    && typeof value.id === 'string'
    && 'title' in value
    && typeof value.title === 'string'
    && 'description' in value
    && typeof value.description === 'string'
    && 'projectId' in value
    && typeof value.projectId === 'string'
    && 'projectName' in value
    && typeof value.projectName === 'string'
    && 'sprintId' in value
    && (typeof value.sprintId === 'string' || value.sprintId === null)
    && 'sprintName' in value
    && (typeof value.sprintName === 'string' || value.sprintName === null)
    && 'assigneeId' in value
    && typeof value.assigneeId === 'string'
    && 'assigneeName' in value
    && typeof value.assigneeName === 'string'
    && 'priority' in value
    && TASK_PRIORITIES.some((priority) => priority === value.priority)
    && 'status' in value
    && TASK_STATUSES.some((status) => status === value.status)
    && 'assignmentResponseStatus' in value
    && ['PENDING', 'ACCEPTED', 'DECLINED'].some((status) => status === value.assignmentResponseStatus)
    && 'startDate' in value
    && typeof value.startDate === 'string'
    && 'dueDate' in value
    && typeof value.dueDate === 'string';
}

@Component({
  selector: 'app-kanban-board',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    CdkDrag,
    CdkDropList,
    CdkDropListGroup,
  ],
  templateUrl: './kanban-board.component.html',
  styleUrl: './kanban-board.component.css',
})
export class KanbanBoardComponent implements OnInit {
  private readonly api = inject(KanbanApiService);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly refreshRequests = new Subject<void>();
  private readonly sprintReloadRequests = new Subject<void>();

  readonly currentUser = this.auth.user;
  readonly projects = signal<ProjectOption[]>([]);
  readonly sprints = signal<SprintOption[]>([]);
  readonly developers = signal<DeveloperOption[]>([]);
  readonly columns = signal<BoardColumn[]>(emptyColumns());
  readonly loadingProjects = signal(true);
  readonly loadingBoard = signal(false);
  readonly projectError = signal('');
  readonly sprintError = signal('');
  readonly boardError = signal('');
  readonly actionError = signal('');
  readonly actionMessage = signal('');
  readonly pendingTaskIds = signal<ReadonlySet<string>>(new Set<string>());
  readonly statuses = TASK_STATUSES;
  readonly priorities = TASK_PRIORITIES;

  readonly filters = new FormGroup({
    projectId: new FormControl('', { nonNullable: true }),
    sprintId: new FormControl('', { nonNullable: true }),
    assigneeId: new FormControl('', { nonNullable: true }),
    priority: new FormControl<TaskPriority | ''>('', { nonNullable: true }),
    status: new FormControl<TaskStatus | ''>('', { nonNullable: true }),
    search: new FormControl('', { nonNullable: true }),
  });

  readonly canEnterColumn: CdkDropList<TaskStatus>['enterPredicate'] = (drag, drop) => {
    const data: unknown = drag.data;
    const targetStatus: unknown = drop.data;
    return isTaskCard(data) && this.isStatus(targetStatus) && this.canMove(data, targetStatus);
  };

  get canReadKanban(): boolean {
    return ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER'].includes(this.currentUser()?.role ?? '');
  }

  ngOnInit(): void {
    if (!this.canReadKanban) {
      this.loadingProjects.set(false);
      return;
    }

    merge(
      this.filters.controls.projectId.valueChanges.pipe(
        startWith(this.filters.controls.projectId.value),
        distinctUntilChanged(),
        tap(() => {
          this.developers.set([]);
          this.sprints.set([]);
          this.sprintError.set('');
          this.filters.patchValue({ sprintId: '', assigneeId: '' }, { emitEvent: false });
        }),
      ),
      this.sprintReloadRequests.pipe(map(() => this.filters.controls.projectId.value)),
    ).pipe(
      switchMap((projectId) => projectId
        ? this.api.listAllProjectSprints(projectId).pipe(
          map((sprints) => ({ sprints, error: '' })),
          catchError((error: unknown) => of({
            sprints: [],
            error: apiErrorMessage(error, "Could not load this project's sprints."),
          })),
        )
        : of({ sprints: [], error: '' })),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe((result) => {
      this.sprints.set(result.sprints);
      this.sprintError.set(result.error);
    });

    merge(
      this.filters.valueChanges.pipe(startWith(this.filters.getRawValue())),
      this.refreshRequests,
    ).pipe(
      map(() => this.filters.getRawValue()),
      debounceTime(150),
      switchMap((filters) => {
        this.loadingBoard.set(true);
        this.boardError.set('');
        return this.loadColumns(filters).pipe(
          tap((columns) => this.columns.set(columns)),
          catchError((error: unknown) => {
            this.boardError.set(apiErrorMessage(error, 'Could not load tasks. Please retry.'));
            return of(null);
          }),
          finalize(() => this.loadingBoard.set(false)),
        );
      }),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe((columns) => {
      if (!columns) return;
      this.developers.update((known) => {
        const byId = new Map<string, DeveloperOption>();
        for (const developer of known) byId.set(developer.id, developer);
        for (const task of columns.flatMap((column) => column.tasks)) {
          byId.set(task.assigneeId, { id: task.assigneeId, name: task.assigneeName });
        }
        return [...byId.values()].sort((first, second) => first.name.localeCompare(second.name));
      });
    });

    this.loadProjects();
  }

  resetFilters(): void {
    this.filters.patchValue({
      sprintId: '',
      assigneeId: '',
      priority: '',
      status: '',
      search: '',
    });
  }

  retry(): void {
    this.refreshRequests.next();
  }

  retryProjects(): void {
    this.loadProjects();
  }

  retrySprints(): void {
    this.sprintError.set('');
    this.sprintReloadRequests.next();
  }

  isPending(taskId: string): boolean {
    return this.pendingTaskIds().has(taskId);
  }

  canChangeStatus(task: TaskCard): boolean {
    return allowedNextStatuses(task, this.currentUser()?.role).length > 0;
  }

  nextStatuses(task: TaskCard): TaskStatus[] {
    return allowedNextStatuses(task, this.currentUser()?.role);
  }

  canMove(task: TaskCard, status: TaskStatus): boolean {
    return !this.loadingBoard()
      && !this.isPending(task.id)
      && canTransitionTask(task, status, this.currentUser()?.role);
  }

 isStatus(value: unknown): value is TaskStatus {
  return typeof value === 'string'
    && TASK_STATUSES.some((status) => status === value);
}
  onStatusSelected(task: TaskCard, event: Event): void {
    if (!(event.target instanceof HTMLSelectElement)) return;
    const nextStatus = event.target.value;
    if (!this.isStatus(nextStatus)) return;
    this.updateStatus(task, nextStatus);
  }

  onDrop(event: CdkDragDrop<TaskStatus, TaskStatus, unknown>): void {
    if (event.previousContainer === event.container) return;
    const data: unknown = event.item.data;
    if (!isTaskCard(data)) return;
    const task = data;
    const nextStatus = event.container.data;
    if (this.canMove(task, nextStatus)) this.updateStatus(task, nextStatus);
  }

  hasActiveFilters(): boolean {
    const filters = this.filters.getRawValue();
    return Boolean(
      filters.sprintId
      || filters.assigneeId
      || filters.priority
      || filters.status
      || filters.search.trim(),
    );
  }

  hasNoTasks(): boolean {
    return this.columns().every((column) => column.count === 0);
  }

  private loadColumns(form: KanbanFilterValue) {
    const statuses: readonly TaskStatus[] = form.status ? [form.status] : TASK_STATUSES;
    const requests = statuses.map((status) => {
      const filters: TaskFilters = {
        projectId: form.projectId,
        sprintId: form.sprintId || undefined,
        assigneeId: form.assigneeId || undefined,
        priority: form.priority || undefined,
        status,
        search: form.search.trim() || undefined,
      };
      return this.api.listAllTasks(filters);
    });

    if (!form.projectId) return of(emptyColumns());
    return forkJoin(requests).pipe(
      map((taskLists) => {
        const tasksByStatus = new Map<TaskStatus, TaskCard[]>();
        statuses.forEach((status, index) => tasksByStatus.set(status, taskLists[index]));
        return TASK_STATUSES.map((status) => {
          const tasks = tasksByStatus.get(status) ?? [];
          return { status, label: STATUS_LABELS[status], tasks, count: tasks.length };
        });
      }),
    );
  }

  private loadProjects(): void {
    this.loadingProjects.set(true);
    this.projectError.set('');
    this.api.listProjects().pipe(
      takeUntilDestroyed(this.destroyRef),
    ).subscribe({
      next: (projects) => {
        this.projects.set(projects);
        this.loadingProjects.set(false);
        if (projects.length === 0) return;
        const selectedId = this.filters.controls.projectId.value;
        if (!projects.some((project) => project.id === selectedId)) {
          this.filters.controls.projectId.setValue(projects[0].id);
        }
      },
      error: (error: unknown) => {
        this.loadingProjects.set(false);
        this.projectError.set(apiErrorMessage(error, 'Could not load your projects.'));
      },
    });
  }

  private updateStatus(task: TaskCard, nextStatus: TaskStatus): void {
    if (this.isPending(task.id) || !canTransitionTask(task, nextStatus, this.currentUser()?.role)) return;

    this.pendingTaskIds.update((pending) => new Set(pending).add(task.id));
    this.actionError.set('');
    this.actionMessage.set('');
    this.api.changeTaskStatus(task.id, nextStatus).pipe(
      takeUntilDestroyed(this.destroyRef),
    ).subscribe({
      next: () => {
        this.actionMessage.set(`"${task.title}" moved to ${STATUS_LABELS[nextStatus]}.`);
        this.loadingBoard.set(true);
        this.pendingTaskIds.update((pending) => {
          const updated = new Set(pending);
          updated.delete(task.id);
          return updated;
        });
        this.refreshRequests.next();
      },
      error: (error: unknown) => {
        this.actionError.set(apiErrorMessage(error, 'The status change was rejected. The board was not updated.'));
        this.loadingBoard.set(true);
        this.pendingTaskIds.update((pending) => {
          const updated = new Set(pending);
          updated.delete(task.id);
          return updated;
        });
        this.refreshRequests.next();
      },
    });
  }
}
