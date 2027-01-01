# Relayboard

<img src="src/main/resources/static/VAADIN/branding/logo.png" width="72" alt="Relayboard logo">

A simplified project management platform demo built with Vortex Forge and jOOQ, showcasing dynamic (custom) fields and a database-defined kanban workflow.

![Shopper journey with activities across the top and stories grouped into releases](../../img/screenshot-story-map-view.png)

Open [Story Map](http://localhost:8081/shopper-journey) to follow a shopper from finding gear through pickup. Use **Add story** above the map and choose an activity and release in the form. Drag a card to move it or open it to edit the story. The original milestone-and-sprint map remains at `/story-map`.

![Task hierarchy in the project management demo](../../img/screenshot-tree-grid-view.png)

**My Tasks** shows your tasks as a Kanban board. A task holds its subtasks, times and comments, and has buttons to start it, send it to review and finish it.

![Kanban board with the tasks of the signed-in user](../../img/screenshot-relayboard-tasks.png)

![Task form with subtasks and time tracking](../../img/screenshot-relayboard-task.png)

A project leads to its own tasks, story map, task hierarchy, sprints and milestones.

![Project page with links to everything that belongs to it](../../img/screenshot-relayboard-project.png)

Use **Workflow** to edit the allowed task transitions while the app runs. Each row has a source and target status, an optional **Require an assignee** check, and an optional **Notify the assignee** action. Task forms, action buttons, and Kanban moves use the same policy on save. A successful transition and its notification commit together.

![Editable list of the allowed task transitions](../../img/screenshot-relayboard-workflow.png)

The bell shows the newest notifications, and **Show all** opens the page with all of them.

![Notifications about tasks, sprints and milestones](../../img/screenshot-relayboard-notifications.png)

## Features

- **Projects**: Project tracking with progress, budget, timelines
- **Tasks**: Task management with types (task, bug, story, epic, subtask), numbered per project
- **Milestones**: Delivery tracking
- **Labels**: Flexible categorization, manageable via the `labels` route
- **Comments, time entries and attachments** on tasks, saved for the signed-in user
- **Dynamic (Custom) Fields**: User-defined fields with JSON storage, rendered as real typed form fields
- **Kanban Workflow**: Jira-like status transition rules, defined in the database

## Database Schema (20 tables)

Core tables: `custom_field_definition`, `workflow_transition`, `project`, `project_member`, `milestone`, `label`, `task`, `task_label`, `task_comment`, `time_entry`, `attachment`

## Dynamic (Custom) Fields

Uses the core `DynamicFieldsConfiguration` feature (see `core/.../config/model/DynamicFieldsConfiguration.java`):

- `custom_field_definition` stores the field metadata (entity type, name, label, type, options, order, required, active)
- Entity tables (`project`, `task`, `milestone`) store the values in a `custom_fields` JSON column
- At form render time each definition row is materialized into the framework's actual field model type
  and bound with its actual Java value type (`String`, `Double`, `LocalDate`, `Boolean`, `Set<String>`)
- Supported types: text, textarea, number, date, select, multiselect, checkbox
- Definitions are manageable at runtime via the `custom-fields` route, with no migration or redeploy needed

![List of custom fields for projects, tasks and milestones](../../img/screenshot-relayboard-custom-fields.png)

Configured in `ProjectManagementConfiguration` via `JooqFormRoute.builder()...dynamicFields(...)`.

## Kanban Workflow

`TaskWorkflow` builds a core `DynamicStateWorkflow` from the `workflow_transition` table and registers the
available checks and actions. `ProjectManagementConfiguration` binds it to `TASK.STATUS` with
`JooqWorkflowDataStore`, so task forms, action buttons and Kanban boards share one definition. Invalid
target columns don't accept drops, and rejected transitions show a notification.

## Technology

- jOOQ (type-safe SQL with enum support)
- PostgreSQL
- Liquibase
- Spring Boot
- Java 25

## Getting Started

The database runs in a PostgreSQL container that Gradle starts with Podman or Docker.

```bash
./gradlew :examples:relayboard:bootRun --args='--server.port=8081'
```

Access: http://localhost:8081

## Missing Features in Core

The following features are currently missing in the Vortex Forge core but would greatly benefit this demo:

- **Gantt Chart**: A dedicated Gantt chart component for visualizing project timelines and dependencies.
- **Rich Comment Component**: A specialized timeline/chat UI component for comments, replacing the basic list view.

## High Priority Tasks

Features that would be expected in a full implementation:

- **Project Dashboard**: Visualizations like Burn-down charts and velocity tracking.

See [DEMO_OVERVIEW.md](../DEMO_OVERVIEW.md) for architecture details.
