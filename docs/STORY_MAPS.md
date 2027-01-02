# Demo story maps

Use these maps with the [persona guide](PERSONAS.md). Each demo follows the main activities of its users. Pick a story for a focused run or use a persona's broader goal for an open-ended walk-through. Follow unexpected clues in either mode and record discoveries even when they fall outside the map.

- Start with the bold stories when time is short. Give the agent the persona, starting state and goal. Check the expected result afterward. Let the agent find its own way from the public landing page, the first page after sign-in, or a link the persona actually received.
- Each story lists who should try it. If the story includes a handoff, switch to the next persona in a separate browser context and let them discover what the previous person left. If personas share a seeded account, use distinct fixture accounts when checking permissions or handing work from one person to another.
- A boundary story gives the assigned persona a reason to check what they can see or do. Leave other stories to the assigned roles. Apply Toni, Mila, Sam, Kai, Nadia, Grace and Anton as behavior, device, accessibility, locale or time-zone variations of an assigned role, staying within the guardrails in [docs/PERSONAS.md](PERSONAS.md) (the five PostgreSQL demos only; modern Chromium; `1440×900`+ desktop, ultrawide, tablet and smartphone; no `1366×768` or SQLite examples).
- Record the story, persona, commit, fixture and browser settings. Mark the result as completed, assisted, blocked or skipped. Capture the actions and a screenshot or trace for a finding. If a capability is still an open question, record what the persona found.
- Use disposable fixtures. Run Mergeyard and Fader from a disposable working directory so their local Git repositories and uploads are isolated as well. Use Mailpit for stories that need email.

## Relayboard

Start with a project that has open and overdue work, a sprint, a milestone and an assigned task Jonas can start. Give Sabine viewer access to that project.

| Activity | Story | Personas | Expected result |
| --- | --- | --- | --- |
| Find work | **Decide which task to start today** | Jonas | Jonas can identify his next task and see its project, priority and due date before starting it. |
| Do work | **Start the task, log two hours, leave a comment and send it for review** | Jonas | The task reaches review and shows the comment and one two-hour entry. |
| Follow work | Act on a task notification | Jonas | The notification leads to its task, where Jonas can see what changed. |
| Plan delivery | Find what is overdue, rebalance work and plan the next sprint | Erika | The overdue view identifies the responsible people. The reassigned task and sprint plan show the intended changes. |
| Follow delivery | Understand what is delayed and whether the project is on track | Sabine | The project shows progress and delayed work. Sabine can read it without seeing edit actions, workflow settings or the user list. |
| Onboard | Give a new colleague access to the project and their first task | Max → Lena | Lena can sign in with the intended role and discover the assigned task. |
| Onboard | Request access and return after approval | Yuna → Max → Yuna | Yuna understands that approval is pending. Max unlocks the account, and Yuna can then sign in. |

Lena is the new developer in Max's existing persona goal. Give her a separate account during that handoff.

## Slotwell

Use two companies with distinct names and staff, a service with available times, and a specialist with an existing appointment on the day they will report sick.

| Activity | Story | Personas | Expected result |
| --- | --- | --- | --- |
| Book | **Book a service on a phone** | Nora | The guest sees the company, service and time in the confirmation. The appointment appears on the staff calendar and the guest receives a management link. |
| Book | Book by phone for a returning customer and for a new caller | Kim | The returning customer is reused. The new customer's details can be entered during booking, and both appointments appear on the calendar. |
| Manage appointments | **Move an appointment from its email, then cancel it** | Nora | The move shows the new time and frees the previous slot. Cancellation frees the new slot. Emails and the staff calendar reflect the changes. |
| Manage appointments | Check today's schedule and report sick for tomorrow | Robin | The personal view identifies Robin's appointments. Tomorrow's absence removes free times and makes existing appointments that need attention visible. |
| Set availability | Change opening hours and offer a service | Alex | Eligible times for that service reflect the new hours. The change is confined to Alex's company. |
| Onboard | Invite a colleague and join the company | Alex → Yuna | Staff entry requires an invitation. Yuna can accept the emailed invitation and sign in with the assigned role. The used link cannot be used again. |
| Work across companies | Switch companies and return | Max | The active company is clear throughout. Records and available actions match Max's role in each company. |
| Check company access | Look for a known record belonging to the other company | Alex | The other company's customer or appointment is absent from Alex's staff views. |

## Mergeyard

Use a public repository with a reviewable change, a private repository with a known membership list, and seeded pipeline outcomes. Use a disposable user for account changes. Enable the demo's SSH option only when that surface is part of the run.

| Activity | Story | Personas | Expected result |
| --- | --- | --- | --- |
| Enter the project | Find out what the service is, sign up and report a first bug | Yuna | Yuna can discover how to register and can find the issue she filed after signing in. |
| Track work | Report a bug and follow the response | John | John can return to the same issue and read the reply. |
| Propose a change | **Open a pull request for an issue and respond to review** | Leo, John | The pull request shows the changed files and review conversation. For Leo's UI change, a reviewer can find the before and after images. |
| Review | **Find a pull request waiting for review and submit a decision** | Erika | Erika can find the pending work, inspect the change and see her decision on the pull request. |
| Investigate CI | Find recent failures and compare a transient failure with a repeatable one | Priya, Erika | The failing job and reason are identifiable. With a fixture containing both outcomes, Priya can tell which failure recurred and report any missing history. |
| Release | Plan a milestone, merge approved work and publish a release | Hanna | Open work remains visible against the milestone. Drafts and requested changes block merging, and the published release appears in the intended repository. |
| Release | Find which version shipped and when | Priya | The repository's release history identifies the version and date. |
| Configure a repository | Create a repository, label and custom field, add a secret and grant access | Max | The label and field are available in the repository workflow. The granted account can see the repository. |
| Manage secrets | Check whether a pipeline secret is configured | Priya | Priya can tell whether the secret is available to the pipeline without seeing its value. |
| Check private access | Compare a member's view with an outsider's view | Omar → John without membership | The member can see the private repository. It stays out of the outsider's UI and API results. |
| Offboard and restore | Create a personal API key, disable a fixture account and restore access with a new password | Omar | The disabled account loses sign-in and API access, plus SSH access when enabled. After reactivation, the new password works and credentials discarded during reactivation stay invalid. |

## Ridgeline

Use a product with several variants, a pickup point that needs a time window and a variant with one unit left. Use the store's simulated payment options.

| Activity | Story | Personas | Expected result |
| --- | --- | --- | --- |
| Find gear | Filter, search by color, sort and save options to compare | Noah | The catalog reflects the selected filters and sort. Saved products can be revisited within the current session. |
| Choose gear | Compare variants, change quantities and return in another tab | Ida, Noah | Availability is clear for each variant. Within the same browser session, Noah can reopen the cart and previous orders in another tab. |
| Order | **Buy a tent on a phone for station pickup** | Ida | Checkout asks for a pickup window when required. The order shows the correct variant, quantity, price and pickup details. |
| Recover at checkout | Retry after a declined test payment | Sven | The cart and stock are intact after the decline. Paying at pickup produces one order Sven can open from the confirmation email. |
| Recover at checkout | Compete for the last unit | Sven, Ida in separate sessions | One order claims the unit. The other shopper sees a useful availability message and keeps their cart. |
| Fulfill | **Prepare the order and hand it over** | Max → Ida | Staff can identify today's orders and move one through ready and picked-up states. Ida receives the ready email and can see the new status. |
| Cancel | Cancel a separate open order as shopper or staff | Ida, Max | The cancellation is visible and returns stock once. |
| Manage stock | Receive a delivery while a shopper orders the same variant | Klara, Sven | A stale stock edit is surfaced, and the quantity after resolution accounts for both the order and the delivery. |
| Manage the catalog | Prepare a product, publish it, then retire it after a sale | Klara | The draft stays out of the shop until ready. The retired product disappears from the shop and earlier orders retain their details. |
| Onboard | Request and approve staff access | Yuna → Max → Yuna | Yuna understands the approval step and cannot see orders while pending. After approval, Yuna can sign in and open the staff board. |

## Fader

Use the built-in catalog and a permitted WAV or MP3 for uploads. Keep the same anonymous browser session for returning-listener stories. Use a fresh session to check that personal library items are scoped to their owner.

| Activity | Story | Personas | Expected result |
| --- | --- | --- | --- |
| Discover | Find a track using a genre or a misspelled name | Mika | The intended tracks are identifiable in search results. Record which queries work and how the UI helps when a query returns nothing. |
| Listen | **Start a track and browse to its artist while it plays** | Mika | Playback continues in the same tab, and the bottom bar can pause, seek and skip. |
| Collect | **Build and edit a playlist with a repeated track** | Tessa | Both entries can be reordered by drag or buttons. Removing one leaves the other. The new name and order survive a reload, and Shuffle plays from the playlist. |
| Return | Like tracks and replay a recent track | Dario | The likes are still available in the same session, and History lists each track once by most recent playback. |
| Recover | Delete a playlist by mistake | Dario | The playlist is removed while its tracks stay in the shared catalog. Record whether the UI offered a warning or a way to recover it. |
| Contribute | **Upload a track to an existing release and play it** | Lina | The new track appears on the selected release and plays. Missing fields, unsupported formats and files over the size limit produce usable feedback. |
| Check library access | Open the catalog in a fresh session after saving a playlist | Tessa, Dario | The public catalog is still available. Personal playlists, likes and history from the other session are absent. |
