# Mergeyard

<img src="src/main/resources/static/VAADIN/branding/logo.png" width="72" alt="Mergeyard logo">

A simplified GitHub/GitLab-style platform demo built with Vortex CRUD and jOOQ, showcasing custom fields support.

The dashboard shows issues you reported or were assigned, and pull requests you opened. Hover over the bars for counts, or open a table row to see the issue or pull request.

![Mergeyard's workload and pull request dashboard](../../img/screenshot-mergeyard-dashboard.png)

![Repository browser and main navigation](../../img/screenshot-dev-repositories.png)

The main menu contains Dashboard, Repositories, My Issues, My Pull Requests, Organizations and Settings. Open a repository to find its milestones, releases, pipelines and pipeline secrets. Settings groups Profile and SSH Keys, with Users and Custom Fields shown to administrators.

![Repository overview and repository tools](../../img/screenshot-dev-repository.png)

## Features

- **Repositories**: Code repository management with visibility controls
- **Organizations**: Team structure
- **Issues**: Bug tracking and feature requests
- **Pull Requests**: Code review workflow
- **Milestones**: Release planning
- **Labels**: Flexible categorization
- **Comments**: Collaboration on issues and PRs
- **Custom Fields**: User-defined fields with JSON storage

## Database Schema (12 tables)

Core tables: `custom_field_definition`, `organization`, `organization_member`, `repository`, `repository_collaborator`, `label`, `milestone`, `issue`, `issue_label`, `pull_request`, `pull_request_label`, `comment`

## Custom Fields System

Uses a meta table approach:
- `custom_field_definition` - Stores field metadata (type, validation, options)
- Entity tables have `custom_fields` JSON column for values
- Supports: text, number, date, select, multiselect, checkbox

## Technology

- jOOQ 3.19.22 (type-safe SQL with enum support)
- SQLite 3.47.1.0
- Liquibase 4.29.0
- Spring Boot
- Java 21

## Getting Started

```bash
./gradlew :examples:jooq-dev-platform-demo:bootRun --args='--server.port=8082'
```

Access: http://localhost:8082

## Repository navigation

Open [repository 1](http://localhost:8082/repositories/1) and choose **Releases**. The list shows two seeded releases. [Repository 2](http://localhost:8082/repositories/2/releases) has a separate release. Use the back arrow to return to the repository. The create dialog starts with the current repository selected.

![Releases for demo-repo](../../img/screenshot-dev-releases.png)

The original global URLs remain available for bookmarks. Hiding them from the menu does not change permissions. A useful next test would be to check access to an individual child record when a user changes the repository ID in the URL.

See [DEMO_OVERVIEW.md](../DEMO_OVERVIEW.md) for the other scenarios and core limitations.
