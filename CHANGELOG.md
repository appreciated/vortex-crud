# Changelog

Back to the [main README](README.md).

## 0.8.1

### Highlights

- **Multi-tenancy:** `JooqTenantDataStore` and `JpaTenantDataStore` separate the tenants of a shared database. Slotwell shows it with several companies.
- **History and trash:** `AuditLog` records who changed what, including the API key that was used. `withTrash` keeps deleted records, so that users can restore them.
- **Global search:** a panel in the header, also opened with Ctrl+K. Results are grouped by page and show readable details. A `SearchTarget` chooses the fields that are shown or replaces the search, and `minSearchLength` ignores shorter texts.
- **Filters:** lists have a filter bar with an input that suits each field, and links that can be shared. Calendars have quick filters with `filterToggle`.
- **References:** inputs configure their order, search fields, minimum length and search, and can create a missing record.
- **Calendars:** open today or on a configured date, and show whole days and labels of references.
- **Settings:** a title and a way back on nested pages, plain values for users who can't change them, and optionally one button that saves everything.
- **Notifications:** `NotificationsRoute` is a page with all notifications of the user. The bell links to it, whatever path it has. With `linkField`, choosing a notification opens what it is about and marks it as read.
- **Boards:** cards show more fields with `details`, such as the priority, the due date or the label of a reference.
- **New records:** entries of a many-to-many field with chips, such as the roles of a user, can be chosen before the record is saved.
- **Slotwell:** several companies, a REST and GraphQL API, a public booking page that only offers free times, opening hours and absences.

### Fixed

- Removing an entry of a many-to-many list deleted the record itself. Now only the connection is removed.
- With JPA, connections were not removed unless the entity implements `equals`.
- Lists in forms failed when opening or adding an entry if no `dialogFactory` was configured. They have a default now.
- Adding to a many-to-many list ignored the existing connections.
- Saving a form changed values that the user didn't touch, such as empty texts and fractions of seconds.
- Permissions of routes below a base path were not checked correctly.
- A docked form covered the buttons in the header, such as the logout.
- Long labels, such as the German ones, made the notification panel scroll sideways.
- Reloading or closing the page discarded the input of a form without a warning. So did closing a dialog with Escape or a click next to it, and opening another record in a docked form.
- Notifications showed their time as if the server were in UTC, such as one hour ahead in Germany. `timeZone` sets another zone than that of the server.
- After staying on a form with unsaved changes, the menu and the back button did nothing.
- On narrow screens, dialogs on top of a form that docks on wide ones did not appear.
- Long texts made their input grow without a limit. It scrolls after ten lines.

### Upgrading

- **Texts:** core needs new ones, depending on what an application uses: `search.too-short` and `search.shortcut` for a `SearchRoute`, more `list.filter.*` for the filter bar, `history.*` for an audit log, `trash.*` for a trash, `settings.read-only` for settings and `button.more-actions` for forms with actions. The startup check names every missing one. Copy them from the example applications.
- **Hooks** of datastores run in the transaction of the write. A hook that fails after the change now rolls it back.
- **`GlobalSearchService.search`** takes the `SearchRoute`, and `SearchResult` has a `description`. This only matters to code that calls the search itself.
- **Many-to-many lists:** removing an entry no longer deletes the record. Offer deleting on the page of the record instead.
