# Unified PostgreSQL ER diagram

The diagram represents the target `neuroforge_unified` schema. The approval-history table and the extra assignment-history columns are retained for M2 compatibility but are not fully mapped by current Java entities.

```mermaid
erDiagram
    USERS {
        uuid id PK
        varchar full_name
        varchar email UK
        varchar password_hash
        varchar role
        varchar status
        timestamptz created_at
    }
    SKILLS {
        uuid id PK
        varchar name UK
    }
    USER_SKILLS {
        uuid user_id PK, FK
        uuid skill_id PK, FK
    }
    USER_APPROVALS {
        uuid id PK
        uuid user_id FK
        varchar decision
        uuid reviewed_by_user_id FK
        timestamptz reviewed_at
    }
    PROJECTS {
        uuid id PK
        varchar name
        date start_date
        date deadline
        varchar status
        varchar assignment_status
        varchar workspace_status
        uuid manager_id FK
        uuid created_by_id FK
    }
    PROJECT_MEMBERS {
        uuid id PK
        uuid project_id FK
        uuid user_id FK
        uuid added_by_id FK
        timestamptz added_at
    }
    PROJECT_ASSIGNMENT_HISTORY {
        uuid id PK
        uuid project_id FK
        uuid previous_manager_id FK
        uuid new_manager_id FK
        uuid changed_by_id FK
        timestamptz changed_at
        varchar assignment_status
        timestamptz assigned_at
        timestamptz responded_at
    }
    PROJECT_TASKS {
        uuid id PK
        uuid project_id FK
        uuid assignee_id FK
        uuid created_by_id FK
        varchar priority
        varchar status
        varchar workflow_status
        varchar assignment_response_status
        date start_date
        date deadline
    }
    TASK_HISTORY {
        uuid id PK
        uuid task_id FK
        uuid actor_id FK
        varchar event_type
        text previous_value
        text new_value
        varchar details
        timestamptz occurred_at
    }
    SPRINTS {
        uuid id PK
        uuid project_id FK
        varchar name
        date start_date
        date end_date
        varchar status
    }
    SPRINT_TASKS {
        uuid id PK
        uuid sprint_id FK
        uuid task_id FK
        uuid project_id
        timestamptz added_at
    }
    NOTIFICATIONS {
        uuid id PK
        uuid recipient_id FK
        uuid actor_id FK
        uuid task_id FK
        uuid sprint_id FK
        varchar event_type
        boolean is_read
        timestamptz created_at
    }

    USERS ||--o{ USER_SKILLS : has
    SKILLS ||--o{ USER_SKILLS : includes
    USERS ||--o{ USER_APPROVALS : subject
    USERS ||--o{ USER_APPROVALS : reviewer
    USERS ||--o{ PROJECTS : manages
    USERS ||--o{ PROJECTS : creates
    PROJECTS ||--o{ PROJECT_MEMBERS : includes
    USERS ||--o{ PROJECT_MEMBERS : member
    PROJECTS ||--o{ PROJECT_ASSIGNMENT_HISTORY : records
    USERS ||--o{ PROJECT_ASSIGNMENT_HISTORY : manager_or_actor
    PROJECTS ||--o{ PROJECT_TASKS : contains
    USERS ||--o{ PROJECT_TASKS : assignee_or_creator
    PROJECT_TASKS ||--o{ TASK_HISTORY : records
    USERS o|--o{ TASK_HISTORY : actor
    PROJECTS ||--o{ SPRINTS : plans
    SPRINTS ||--o{ SPRINT_TASKS : groups
    PROJECT_TASKS ||--o| SPRINT_TASKS : assigned_once
    USERS ||--o{ NOTIFICATIONS : recipient
    USERS o|--o{ NOTIFICATIONS : actor
    PROJECT_TASKS o|--o{ NOTIFICATIONS : task_event
    SPRINTS o|--o{ NOTIFICATIONS : sprint_event
```

`SPRINT_TASKS.project_id` is intentionally populated by a database trigger; composite foreign keys tie its sprint and task to the same project. It is not an entity field.
