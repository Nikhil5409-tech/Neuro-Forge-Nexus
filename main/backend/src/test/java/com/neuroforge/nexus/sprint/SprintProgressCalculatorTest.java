package com.neuroforge.nexus.sprint;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SprintProgressCalculatorTest {
    private final SprintProgressCalculator calculator = new SprintProgressCalculator();

    @Test
    void reportsZeroProgressForEmptySprint() {
        var result = calculator.calculate(UUID.randomUUID(), 0, 0);

        assertEquals(0, result.totalTasks());
        assertEquals(0, result.remainingTasks());
        assertEquals("0.00", result.completionPercentage().toPlainString());
    }

    @Test
    void roundsProgressAndBoundsCompletedCount() {
        var result = calculator.calculate(UUID.randomUUID(), 3, 1);
        assertEquals("33.33", result.completionPercentage().toPlainString());
        assertEquals(2, result.remainingTasks());

        var overcounted = calculator.calculate(UUID.randomUUID(), 2, 5);
        assertEquals(2, overcounted.completedTasks());
        assertEquals(0, overcounted.remainingTasks());
        assertEquals("100.00", overcounted.completionPercentage().toPlainString());

        var invalidCounts = calculator.calculate(UUID.randomUUID(), -2, -1);
        assertEquals(0, invalidCounts.totalTasks());
        assertEquals(0, invalidCounts.completedTasks());
        assertEquals("0.00", invalidCounts.completionPercentage().toPlainString());
    }
}
