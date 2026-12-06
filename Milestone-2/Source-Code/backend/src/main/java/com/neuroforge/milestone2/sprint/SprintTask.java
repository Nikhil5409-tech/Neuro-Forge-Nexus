package com.neuroforge.milestone2.sprint;

import com.neuroforge.milestone2.task.Task;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "sprint_tasks", schema = "milestone2")
public class SprintTask {
    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "sprint_id", nullable = false)
    private Sprint sprint;

    @ManyToOne(optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    protected SprintTask() {
    }

    public SprintTask(Sprint sprint, Task task) {
        this.sprint = sprint;
        this.task = task;
    }

    public UUID getId() { return id; }
    public Sprint getSprint() { return sprint; }
    public Task getTask() { return task; }
}
