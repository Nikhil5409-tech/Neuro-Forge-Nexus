package com.neuroforge.milestone2.sprint;

import java.util.UUID;

public interface SprintTaskProgressView {
    UUID getSprintId();
    Long getTotalTasks();
    Long getCompletedTasks();
}
