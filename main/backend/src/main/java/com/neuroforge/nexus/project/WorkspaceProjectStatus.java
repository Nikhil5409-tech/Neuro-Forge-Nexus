package com.neuroforge.nexus.project;

public enum WorkspaceProjectStatus {
    PLANNED,
    ACTIVE,
    COMPLETED;

    public static boolean allowsTransition(WorkspaceProjectStatus current, WorkspaceProjectStatus next) {
        return current == PLANNED && next == ACTIVE
                || current == ACTIVE && next == COMPLETED
                || current == COMPLETED && next == ACTIVE;
    }
}
