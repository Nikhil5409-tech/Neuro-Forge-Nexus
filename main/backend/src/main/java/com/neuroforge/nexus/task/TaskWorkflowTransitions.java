package com.neuroforge.nexus.task;

public final class TaskWorkflowTransitions {
    private TaskWorkflowTransitions() { }

    public static boolean isAllowed(TaskWorkflowStatus previous, TaskWorkflowStatus next, boolean manager) {
        return switch (previous) {
            case TO_DO -> next == TaskWorkflowStatus.IN_PROGRESS;
            case IN_PROGRESS -> next == TaskWorkflowStatus.TO_DO || next == TaskWorkflowStatus.DONE;
            case DONE -> manager && next == TaskWorkflowStatus.IN_PROGRESS;
        };
    }
}
