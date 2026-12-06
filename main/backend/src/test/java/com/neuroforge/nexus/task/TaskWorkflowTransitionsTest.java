package com.neuroforge.nexus.task;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskWorkflowTransitionsTest {
    @Test
    void enforcesKanbanTransitionsAndManagerOnlyReopen() {
        assertTrue(TaskWorkflowTransitions.isAllowed(TaskWorkflowStatus.TO_DO, TaskWorkflowStatus.IN_PROGRESS, false));
        assertTrue(TaskWorkflowTransitions.isAllowed(TaskWorkflowStatus.IN_PROGRESS, TaskWorkflowStatus.DONE, false));
        assertFalse(TaskWorkflowTransitions.isAllowed(TaskWorkflowStatus.TO_DO, TaskWorkflowStatus.DONE, true));
        assertFalse(TaskWorkflowTransitions.isAllowed(TaskWorkflowStatus.DONE, TaskWorkflowStatus.IN_PROGRESS, false));
        assertTrue(TaskWorkflowTransitions.isAllowed(TaskWorkflowStatus.DONE, TaskWorkflowStatus.IN_PROGRESS, true));
    }
}
