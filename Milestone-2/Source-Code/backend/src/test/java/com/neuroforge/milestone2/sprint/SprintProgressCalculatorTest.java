package com.neuroforge.milestone2.sprint;

import com.neuroforge.milestone2.project.Project;
import com.neuroforge.milestone2.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintProgressCalculatorTest {
    @Mock private SprintTaskRepository sprintTasks;

    @Test
    void progressUsesDoneTasksAndRoundsPercentToTwoPlaces() {
        SprintProgressCalculator calculator = new SprintProgressCalculator(sprintTasks);
        Sprint sprint = sprint();
        SprintTaskProgressView row = org.mockito.Mockito.mock(SprintTaskProgressView.class);
        when(row.getSprintId()).thenReturn(sprint.getId());
        when(row.getTotalTasks()).thenReturn(3L);
        when(row.getCompletedTasks()).thenReturn(1L);
        when(sprintTasks.calculateProgress(List.of(sprint.getId()), TaskStatus.DONE)).thenReturn(List.of(row));

        var result = calculator.calculate(List.of(sprint)).get(sprint.getId());

        assertEquals(3, result.totalTasks());
        assertEquals(1, result.completedTasks());
        assertEquals(2, result.remainingTasks());
        assertEquals("33.33", result.completionPercentage().toPlainString());
    }

    @Test
    void emptySprintProgressIsZero() {
        SprintProgressCalculator calculator = new SprintProgressCalculator(sprintTasks);
        Sprint sprint = sprint();
        when(sprintTasks.calculateProgress(List.of(sprint.getId()), TaskStatus.DONE)).thenReturn(List.of());

        var result = calculator.calculate(List.of(sprint)).get(sprint.getId());

        assertEquals(0, result.totalTasks());
        assertEquals(0, result.completedTasks());
        assertEquals("0.00", result.completionPercentage().toPlainString());
    }

    private Sprint sprint() {
        Project project = new Project("Project", "Description", LocalDate.now(), LocalDate.now().plusDays(10), null);
        ReflectionTestUtils.setField(project, "id", UUID.randomUUID());
        Sprint sprint = new Sprint("Sprint", null, null, project, LocalDate.now(), LocalDate.now().plusDays(5));
        ReflectionTestUtils.setField(sprint, "id", UUID.randomUUID());
        return sprint;
    }
}
