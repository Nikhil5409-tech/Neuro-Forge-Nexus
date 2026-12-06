package com.neuroforge.milestone2.task;

import com.neuroforge.milestone2.task.dto.TaskResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

@ExtendWith(MockitoExtension.class)
class TaskControllerTest {
    @Mock
    private TaskService taskService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = standaloneSetup(new TaskController(taskService))
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    void taskListReturnsPagedJsonAndForwardsSprintFilter() throws Exception {
        UUID sprintId = UUID.randomUUID();
        UUID taskId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        UUID developerId = UUID.randomUUID();
        Instant timestamp = Instant.parse("2026-01-01T00:00:00Z");
        TaskResponse task = new TaskResponse(
                taskId,
                "Kanban task",
                "Task details",
                projectId,
                "Project",
                sprintId,
                "Sprint 1",
                developerId,
                "Developer",
                developerId,
                "Project Manager",
                TaskPriority.MEDIUM,
                TaskStatus.TO_DO,
                AssignmentResponseStatus.PENDING,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 10),
                timestamp,
                timestamp
        );
        when(taskService.list(
                any(), any(), any(), any(), any(), any(), any(), any(Pageable.class)
        )).thenReturn(new PageImpl<>(
                new ArrayList<>(List.of(task)),
                PageRequest.of(0, 20),
                1
        ));

        mockMvc.perform(get("/api/tasks").param("sprintId", sprintId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(taskId.toString()))
                .andExpect(jsonPath("$.content[0].sprintId").value(sprintId.toString()))
                .andExpect(jsonPath("$.content[0].sprintName").value("Sprint 1"))
                .andExpect(jsonPath("$.content[0].status").value("TO_DO"));

        ArgumentCaptor<UUID> sprintIdCaptor = ArgumentCaptor.forClass(UUID.class);
        verify(taskService).list(
                isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                sprintIdCaptor.capture(), any(Pageable.class)
        );
        assertEquals(sprintId, sprintIdCaptor.getValue());
    }
}
