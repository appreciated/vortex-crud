# Vortex CRUD Demo Applications

Start a demo from the repository root with Java 21 and the Gradle wrapper. Each README includes screenshots and local setup.

| Demo | Try it |
| --- | --- |
| [Fader](jooq-music-demo/README.md) | Play music while navigating, search by artist and reorder duplicate tracks |
| [Ridgeline](jooq-shopping-demo/README.md) | Browse gear, choose options and try ordering the last tent from two sessions |
| [Relayboard](jooq-project-management-demo/README.md) | Map the shopper journey across releases and browse hierarchical tasks |
| [Mergeyard](jooq-dev-platform-demo/README.md) | See your issues and pull requests by state, then explore repositories and pipelines |
| [Slotwell](jooq-ressource-planner-demo/README.md) | Compare weekly appointment load and share a booking link |

## What the demos reveal about core

- **Navigation and state.** `PageRoute` composes fresh sections and passes URL query parameters to them. Fader keeps playback in the UI-scoped layout so changing the search or artist leaves the audio element in place.
- **Related lists.** Set `parentRouteName` and `parentRouteField` together on a `ListRoute` to filter its records and prefill the create dialog. The development platform uses this for repository tools. Apply authorization separately to direct record URLs.
- **Guest access.** With IAM enabled, a standalone view must opt in through both `@AnonymousAllowed` and `Application.publicViews`. The planner exposes the booking form while staff keep their usual sign-in.
- **Multi-step forms.** `StepperForm` validates individual steps and the full form. Ridgeline inserts a pickup window when the shopper chooses Central station.
- **Table filters.** Opt in to per-column substring filters on text fields in a `ListRoute`. Both SQLite examples demonstrate filtering project names and descriptions.

### Next use cases to test

| Scenario | What to verify | Current limitation |
| --- | --- | --- |
| Two guests choose the same time | Only one confirmation survives, even across instances | The planner serializes guest submissions in one JVM. A shared reservation mechanism would also protect staff writes and other instances. |
| A playlist contains the same song twice | Reorder or remove exactly one occurrence | Fader models each occurrence and rebalances positions in its view. Other ordered collections would need similar code. |
| A large catalog spans artists, albums and tracks | Group and page results without loading every row | Fader filters the small catalog in memory. |
| Two shoppers check out the last item | Reserve stock once, retry checkout safely and retain the price paid | Ridgeline coordinates its data stores in a transaction on a single SQLite connection. Core has no backend-independent transaction boundary for this workflow. |

## Custom Fields System

The project management and development platform demos implement a flexible custom fields architecture using JSON storage and meta tables. Both use `DynamicFieldsConfiguration` to render typed form inputs from definitions. The project management demo also uses `DynamicKanbanWorkflow` with the `workflow_transition` table to configure transitions at runtime.

### Architecture

```
┌──────────────────────┐         ┌──────────────────────┐
│ custom_field_        │         │   Entity Tables      │
│   definition         │────────▶│                      │
│                      │         │ • id                 │
│ • entity_type        │         │ • name               │
│ • field_name         │         │ • custom_fields ◄────┤
│ • field_label        │         │   (JSON)             │
│ • field_type         │         └──────────────────────┘
│ • options (JSON)     │
│ • validation_rules   │
└──────────────────────┘
```

### Meta Table Schema

```sql
CREATE TABLE custom_field_definition (
    entity_type VARCHAR(50) NOT NULL,    -- 'project', 'task', 'issue'
    field_name VARCHAR(100) NOT NULL,    -- Database identifier
    field_label VARCHAR(100) NOT NULL,   -- UI display name
    field_type VARCHAR(50) NOT NULL,     -- text, number, date, select, checkbox
    options TEXT,                        -- JSON: ["Option 1", "Option 2"]
    validation_rules TEXT,               -- JSON: {"min": 0, "max": 100}
    is_required BOOLEAN,
    UNIQUE(entity_type, field_name)
);
```

### Entity Storage

```sql
CREATE TABLE project (
    id INTEGER PRIMARY KEY,
    name VARCHAR(200),
    description TEXT,
    custom_fields TEXT  -- JSON: {"client_name": "ACME", "contract_value": 50000}
);
```

### Supported Field Types

- **text** - Single-line text input
- **number** - Numeric input with validation
- **date** - Date picker
- **select** - Dropdown (options in JSON)
- **multiselect** - Multi-select dropdown
- **checkbox** - Boolean toggle

### Example Usage

**Define custom field:**
```sql
INSERT INTO custom_field_definition
(entity_type, field_name, field_label, field_type, is_required)
VALUES
('project', 'client_name', 'Client Name', 'text', 1);
```

**Store value:**
```sql
UPDATE project
SET custom_fields = '{"client_name": "ACME Corporation"}'
WHERE id = 1;
```

**Query by custom field (SQLite):**
```sql
SELECT * FROM project
WHERE json_extract(custom_fields, '$.client_name') = 'ACME Corporation';
```

### Benefits

✅ No schema migrations needed
✅ Unlimited custom fields per entity
✅ Type-safe validation
✅ Multi-tenant friendly
✅ Dynamic UI generation

## Regenerating screenshots

With Playwright Chromium installed, run the opt-in capture tests from the repository root. They use isolated SQLite databases.

```bash
./gradlew -DcaptureScreenshots=true :examples:jooq-music-demo:test :examples:jooq-dev-platform-demo:test :examples:jooq-ressource-planner-demo:test :examples:jooq-project-management-demo:test :examples:jooq-shopping-demo:test :examples:jooq-sqlite-example:test
```
