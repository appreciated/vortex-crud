# Mergeyard

<img src="src/main/resources/static/VAADIN/branding/logo.png" width="72" alt="Mergeyard logo">

A simplified GitHub/GitLab-style platform demo built with Vortex Forge and jOOQ, showcasing custom fields support.

The dashboard shows issues you reported or were assigned, and pull requests you opened. Hover over the bars for counts, or open a table row to see the issue or pull request.

![Mergeyard's workload and pull request dashboard](../../img/screenshot-mergeyard-dashboard.png)

![Repository browser and main navigation](../../img/screenshot-dev-repositories.png)

The main menu contains Dashboard, Repositories, My Issues, My Pull Requests, Organizations and Settings. Open a repository to find its milestones, releases, pipelines and pipeline secrets. Settings groups Profile and SSH Keys, with Users and Custom Fields shown to administrators.

![Repository overview and repository tools](../../img/screenshot-dev-repository.png)

An issue keeps its comments, labels and custom fields in one form.

![Issue with comments, labels and a custom field](../../img/screenshot-mergeyard-issue.png)

A pipeline runs the steps of its YAML definition and lists the jobs.

![Pipeline with its definition and jobs](../../img/screenshot-mergeyard-pipeline.png)

The bell shows the newest notifications, and **Show all** opens the page with all of them.

![Notifications about issues, pull requests and pipelines](../../img/screenshot-mergeyard-notifications.png)

## Features

- **Repositories**: Code repository management with visibility controls. A new repository gets an empty Git repository. With `devplatform.ssh.enabled=true` its page shows the address to clone from
- **Organizations**: Team structure
- **Issues**: Bug tracking and feature requests
- **Pull Requests**: Shows the commits and changed files of a branch, with reviews and comments. Merging adds a merge commit to the target branch in Git
- **Milestones**: Release planning
- **Labels**: Flexible categorization
- **Comments**: Collaboration on issues and PRs
- **Custom Fields**: User-defined fields with JSON storage

## Database Schema (29 tables)

Core tables: `custom_field_definition`, `organization`, `organization_member`, `repository`, `repository_collaborator`, `label`, `milestone`, `issue`, `issue_label`, `pull_request`, `pull_request_label`, `pull_request_review`, `comment`

## Custom Fields System

Uses a meta table approach:
- `custom_field_definition` - Stores field metadata (type, validation, options)
- Entity tables have `custom_fields` JSON column for values
- Supports: text, number, date, select, multiselect, checkbox

## Technology

- jOOQ (type-safe SQL with enum support)
- PostgreSQL
- Liquibase
- Spring Boot
- Java 25

## Getting Started

The database runs in a PostgreSQL container that Gradle starts with Podman or Docker.

```bash
./gradlew :examples:mergeyard:bootRun --args='--server.port=8082'
```

Access: http://localhost:8082

## API

Repositories, issues and pull requests are available through REST and GraphQL. Issues can also be created and changed. Every user can create API keys under **Settings > API Keys**; passwords are not accepted. The demo comes with one key for an administrator (`mergeyard-demo-key-max`) and one for a developer (`mergeyard-demo-key-erika`):

```bash
curl -H "Authorization: Bearer mergeyard-demo-key-max" "http://localhost:8082/api/rest/issues?filter.state=OPEN"

curl -H "Authorization: Bearer mergeyard-demo-key-erika" -H "Content-Type: application/json" \
  -d '{"repository": 1, "title": "Reported by CI"}' http://localhost:8082/api/rest/issues

curl -H "Authorization: Bearer mergeyard-demo-key-max" -H "Content-Type: application/json" \
  -d '{"query": "{ issues(size: 5) { total items { number title state } } }"}' http://localhost:8082/api/graphql
```

The OpenAPI document is at `/api/rest/openapi.json`. As in the user interface, a closed issue has to be reopened before it can be in progress again.

Private repositories and everything in them are only visible to administrators, their owner, their collaborators and members of their organization. This applies to the user interface, both APIs and Git over SSH. Pushing also needs write access: only administrators, the owner, collaborators with the permission Write or Admin, and owners and admins of the organization can push. Users only see and manage their own SSH and API keys; administrators have no access to the keys of others. To stop somebody, administrators open `/users` and disable the account. That blocks the login, both APIs and Git over SSH, and ends open sessions. When enabling the account again, they choose whether the old password and keys work again or are discarded; after that, they set a new password in the same form. Nobody can disable their own account, so at least one administrator always remains.

## Sign in with Keycloak

Start Keycloak and then the demo with the `keycloak` profile:

```bash
cd examples/mergeyard && podman compose up -d keycloak && cd ../..
./gradlew :examples:mergeyard:bootRun --args='--server.port=8082 --spring.profiles.active=keycloak'
```

Sign in as `admin@vortex.local` (password `admin`) or `dev@vortex.local` (password `dev`). The first sign-in creates a user in the demo, and the roles come from Keycloak at every sign-in. The demo uses the [OpenID Connect module](../../security/README.md#sign-in-with-openid-connect) for this. API keys of these users have the roles of their last sign-in. API and SSH keys stop working 30 days after it, until the user signs in again.

If you started an older version of this Keycloak before, recreate its container so that it imports the changed realm.

## Review and merge a pull request

Open [the pull requests of repository 1](http://localhost:8082/repositories/1/pull-requests) and choose **Greet people by name**. The page compares the branches, and you can comment, approve or request changes.

![Pull request with changed lines, review buttons and merge button](../../img/screenshot-mergeyard-pull-request.png)

- Only people who can push to the repository can review and merge, and nobody can review their own pull request.
- Drafts, conflicts and requested changes block the merge. The same reviewer has to approve before a merge is possible again.
- Forms follow the same rules, because the workflow of the datastore does the merge.

The other sample repositories have no Git repository, so their pull requests show no changes. If you started an older version of the demo, stop it and delete `demo-repo` in its `repositories` folder. The next start creates it again with the sample branches.

## Repository navigation

Open [repository 1](http://localhost:8082/repositories/1) and choose **Releases**. The list shows two seeded releases. [Repository 2](http://localhost:8082/repositories/2/releases) has a separate release. Use the back arrow to return to the repository. The create dialog starts with the current repository selected.

![Releases for demo-repo](../../img/screenshot-dev-releases.png)

The original global URLs remain available for bookmarks. Hiding them from the menu does not change permissions. A useful next test would be to check access to an individual child record when a user changes the repository ID in the URL.

Opening a **repository** (`/repositories/:id`) or an **organization** (`/organizations/:id`) switches the left sidebar to a scoped menu for that repository or organization (showing a back link, the current record's name, and its child sections such as Issues, Pull Requests, Milestones, Releases, Pipelines, Secrets, Labels, or Organization Repositories and Settings).

See [DEMO_OVERVIEW.md](../DEMO_OVERVIEW.md) for the other scenarios and core limitations.
