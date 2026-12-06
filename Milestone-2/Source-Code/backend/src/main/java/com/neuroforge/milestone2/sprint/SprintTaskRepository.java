package com.neuroforge.milestone2.sprint;

import com.neuroforge.milestone2.task.TaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SprintTaskRepository extends JpaRepository<SprintTask, UUID> {
    boolean existsBySprint_IdAndTask_Id(UUID sprintId, UUID taskId);
    boolean existsByTask_Id(UUID taskId);
    boolean existsByTask_IdAndSprint_Status(UUID taskId, SprintStatus status);
    long countBySprint_Id(UUID sprintId);
    long countBySprint_IdAndTask_Status(UUID sprintId, TaskStatus status);
    Page<SprintTask> findBySprint_Id(UUID sprintId, Pageable pageable);
    Page<SprintTask> findBySprint_IdAndTask_Assignee_Id(UUID sprintId, UUID assigneeId, Pageable pageable);
    List<SprintTask> findByTask_IdOrderBySprint_Id(UUID taskId);
    Optional<SprintTask> findBySprint_IdAndTask_Id(UUID sprintId, UUID taskId);
    List<SprintTask> findByTask_IdInAndSprint_ArchivedAtIsNull(Collection<UUID> taskIds);
    long deleteBySprint_IdAndTask_Id(UUID sprintId, UUID taskId);
    long deleteBySprint_Id(UUID sprintId);

    @Query("""
            select st.sprint.id as sprintId,
                   count(st.id) as totalTasks,
                   sum(case when st.task.status = :doneStatus then 1 else 0 end) as completedTasks
            from SprintTask st
            where st.sprint.id in :sprintIds
            group by st.sprint.id
            """)
    List<SprintTaskProgressView> calculateProgress(
            @Param("sprintIds") Collection<UUID> sprintIds,
            @Param("doneStatus") TaskStatus doneStatus
    );
}
