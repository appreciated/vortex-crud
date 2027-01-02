# Demo story maps

Use these maps with the [persona guide](PERSONAS.md). Run the **bold stories** for a fast smoke pass or use the full tables for a deep audit. Give the persona their starting fixture and goal first, then compare their experience with the expected result. Follow unexpected clues when they affect that goal.

Before a run, verify the journey against the current demo code, seeds and permissions. Choose and preflight evidence tools only for the behavior you need to observe. Capture from the entry point through the outcome or the persona's next decision. Use the persona guide's evidence and reporting format. Apply its device, accessibility, locale and behavior variations to the affected stories.

For handoffs, leave each participant in a separate context and let them discover what the other participant left. If personas share a listed seed account, provision distinct users with equivalent roles for a handoff or a permission comparison. Keep one context only where the story depends on shared cookies. Open links from the actual notification or email in the receiving context.

Run notes are in the persona guide. [Relayboard](PERSONAS.md#relayboard-story-results) · [Slotwell](PERSONAS.md#slotwell-story-results) · [Mergeyard](PERSONAS.md#mergeyard-story-results) · [Fader](PERSONAS.md#fader-story-results)

## Relayboard

Open the demo root and sign in as the assigned persona. Use the seeded projects, sprints, tasks, notifications and shopper journey. Select a project with an open assigned task, overdue work and a milestone. Use fixture setup to give Sabine viewer access to that project and to add a task for Lena when she joins.

| Activity | Story | Personas | Expected result |
| --- | --- | --- | --- |
| Find work | **Decide which task to start today** | Jonas | Jonas can identify his next task and see its project, priority and due date before starting it. |
| Do work | **Start the task, log two hours, leave a comment and send it for review** | Jonas | The task reaches review and shows the comment and one two-hour entry. |
| Follow work | Act on a task notification | Jonas | The notification leads to its task, where Jonas can see what changed. |
| Review work | Pick up a task that was handed over for review | Jonas → Erika | Erika can find the task in her own session and see the review state and handoff comment. |
| Recover a task edit | Leave an unfinished edit, then resume work | Jonas with Toni | A discard warning offers a way back to the edit. Returning and saving produces one change, even after a repeated submission. Capture the warning and reopened task. |
| Plan releases | Add a story to the shopper journey, then reschedule it | Erika | The card shows the chosen activity and release. After rescheduling and reloading, its placement and story details agree. Capture the map at the altered position and check the available edit controls with keyboard input. |
| Plan delivery | Find what is overdue, rebalance work and plan the next sprint | Erika | The overdue view identifies the responsible people. The reassigned task and sprint plan show the intended changes. |
| Follow delivery | Understand what is delayed and whether the project is on track | Sabine | The project shows progress and delayed work. Sabine can read it without seeing edit actions, workflow settings or the user list. |
| Onboard | Give a new colleague access to the project and their first task | Max → Lena | Lena can sign in with the intended role and discover the assigned task. |
| Onboard | Request access and return after approval | Yuna → Max → Yuna | Yuna understands that approval is pending. Max unlocks the account, and Yuna can then sign in. |

## Slotwell

Nora starts at the public booking directory (`/booking`) or with a service link received from staff. Staff start by signing in. Use Harbor Consulting and Lindenhof Physiotherapy, a service with available times, and a specialist with an existing appointment on the day they report sick. Start Mailpit and choose valid dates relative to the seeded schedule.

| Activity | Story | Personas | Expected result |
| --- | --- | --- | --- |
| Book | **Book a service on a phone** | Nora | The guest sees the company, service and time in the confirmation. The appointment appears on the staff calendar and the guest receives a management link. |
| Recover a booking | Try to confirm a slot another guest has just taken | Nora in two guest contexts | Only one confirmation and matching staff entry exist. The other guest sees why the slot is unavailable and can choose another time. Align the two actions with screenshots, a trace or the mail timestamps. |
| Book | Book by phone for a returning customer and for a new caller | Kim | The returning customer is reused. The new customer's details can be entered during booking, and both appointments appear on the calendar. |
| Manage appointments | **Move an appointment from its email, then cancel it** | Nora | The move shows the new time and frees the previous slot. Cancellation frees the new slot. Emails and the staff calendar reflect the changes. |
| Manage appointments | Check today's schedule and report sick for tomorrow | Robin | The personal view identifies Robin's appointments. Tomorrow's absence removes free times and makes existing appointments that need attention visible. |
| Set availability | Change opening hours and offer a service | Alex | Eligible times for that service reflect the new hours. The change is confined to Alex's company. |
| Onboard | Invite a colleague and join the company | Alex → Yuna | Staff entry requires an invitation. Yuna can accept the emailed invitation and sign in with the assigned role. The used link cannot be used again. |
| Work across companies | Switch companies and return | Max | The active company is clear throughout. Records and available actions match Max's role in each company. |
| Check company access | Look for a known record belonging to the other company | Alex | The other company's customer or appointment is absent from Alex's staff views. |

## Mergeyard

Start at the demo root or a project link received from a contributor. Use the seeded repository with **Greet people by name** for review, a private fixture repository with a known membership list, and representative pipeline outcomes. Use a disposable user for account changes. Use REST or GraphQL with a key created by the persona. Enable SSH with `--devplatform.ssh.enabled=true` when the selected story covers Git access. For the optional Keycloak story, run `podman compose up -d keycloak` from `examples/mergeyard`, use port `8082` in the disposable launch and pass `--spring.profiles.active=keycloak`. Use the realm credentials from the demo README. Stop the local Keycloak service afterward if you started it for the run. [Mergeyard setup and accounts](../examples/mergeyard/README.md)

| Activity | Story | Personas | Expected result |
| --- | --- | --- | --- |
| Enter the project | Find out what the service is, sign up and report a first bug | Yuna | Yuna can discover how to register and can find the issue she filed after signing in. |
| Track work | Report a bug and follow the response | John | John can return to the same issue and read the reply. |
| Propose a change | **Open a pull request for an issue and respond to review** | Leo, John | The pull request shows the changed files and review conversation. For Leo's UI change, a reviewer can find the before and after images. |
| Review | **Find a pull request waiting for review and submit a decision** | Erika → Leo | Erika can find the pending work, inspect the change and see her decision saved. Leo sees and can respond to the decision in his own session. |
| Investigate CI | Find recent failures and compare a transient failure with a repeatable one | Priya, Erika | The failing job and reason are identifiable. With a fixture containing both outcomes, Priya can tell which failure recurred and report any missing history. |
| Release | Plan a milestone, merge approved work and publish a release | Hanna | Open work remains visible against the milestone. Drafts and requested changes block merging, and the published release appears in the intended repository. |
| Release | Find which version shipped and when | Priya | The repository's release history identifies the version and date. |
| Configure a repository | Create a repository, label and custom field, add a secret and grant access | Max | The label and field are available in the repository workflow. The granted account can see the repository. |
| Manage secrets | Check whether a pipeline secret is configured | Priya | Priya can tell whether the secret is available to the pipeline without seeing its value. |
| Check private access | Compare a member's view with an outsider's view | Omar → John without membership | The member can see the private repository. It stays out of the outsider's UI and API results. |
| Offboard and restore | Disable a contributor and restore access with a new password | Omar → John with a disposable contributor account | The contributor's open session ends, sign-in fails, and their previously working API key and SSH key stop working when those surfaces are exercised. After reactivation with credential reset, the new password works and discarded credentials stay invalid. |
| Sign in with an identity provider | Use the configured Keycloak sign-in with developer and administrator identities | Erika, Max with the local Keycloak accounts | Each identity returns to Mergeyard from sign-in and sees actions appropriate to its provider role. Check the two roles in separate contexts. |

## Ridgeline

Start shoppers at the public storefront and staff at its staff sign-in link. Use Cirrus Rain Shell for variant availability, Central station for required pickup windows, and Meadow 2P Tent for the last unit. Use the simulated payment choices and Mailpit for order links. Restore the stock fixture between stories that consume the same unit.

- The demo root lands on **Shop**. Shop, product, cart, checkout and receipt are public routes. The storefront creates the guest cart and links to checkout, and staff sign in for the order board. [Ridgeline.java](../examples/ridgeline/src/main/java/com/github/appreciated/vortex_forge/demo/shopping/Ridgeline.java#L83) · [Storefront.java](../examples/ridgeline/src/main/java/com/github/appreciated/vortex_forge/demo/shopping/Storefront.java#L132)
- For Sven's declined-payment run, start with the seeded **Meadow 2P Tent** (Moss, **2 person**, one in stock, $269.00), a fresh guest cart, the default **Riverfront store** pickup and a unique local Mailpit recipient. [Liquibase seed, changeset `store:2`](../examples/ridgeline/src/main/resources/db/changelog/V1.sql#L53)
- The checkout view shows refusal feedback and renders the receipt reached by the email token. Placement runs inside the datastore transaction and queues the confirmation after commit. Existing checkout and mail tests cover rollback, retry and the receipt link. [CheckoutView.java](../examples/ridgeline/src/main/java/com/github/appreciated/vortex_forge/demo/shopping/CheckoutView.java) · [CheckoutService.java](../examples/ridgeline/src/main/java/com/github/appreciated/vortex_forge/demo/shopping/CheckoutService.java#L156) · [OrderMail.java](../examples/ridgeline/src/main/java/com/github/appreciated/vortex_forge/demo/shopping/OrderMail.java) · [CheckoutTest.java](../examples/ridgeline/src/test/java/com/github/appreciated/vortex_forge/demo/shopping/CheckoutTest.java#L114) · [OrderMailTest.java](../examples/ridgeline/src/test/java/com/github/appreciated/vortex_forge/demo/shopping/OrderMailTest.java)

| Activity | Story | Personas | Expected result |
| --- | --- | --- | --- |
| Find gear | Filter, search by color, sort and save options to compare | Noah | The catalog reflects the selected filters and sort. Saved products can be revisited within the current session. |
| Choose gear | Compare variants, change quantities and return in another tab | Ida, Noah | Availability is clear for each variant. Within the same browser session, Noah can reopen the cart and previous orders in another tab. |
| Order | **Buy a tent on a phone for station pickup** | Ida | Checkout asks for a pickup window when required. The order shows the correct variant, quantity, price and pickup details. |
| Recover at checkout | Retry after a declined test payment | Sven | Review explains the refusal. Cart, stock and contact details survive and Review clears the old refusal after payment changes. The retry places one order and emails a receipt that opens in a fresh session. |
| Recover at checkout | Compete for the last unit | Sven, Ida in separate sessions | One order claims the unit. The other shopper sees a useful availability message and keeps their cart. |
| Fulfill | **Prepare the order and hand it over** | Max → Ida | Staff can identify today's orders and move one through ready and picked-up states. Ida receives the ready email and can see the new status. |
| Cancel | Cancel a separate open order as shopper or staff | Ida, Max | The cancellation is visible and returns stock once. |
| Manage stock | Receive a delivery while a shopper orders the same variant | Klara, Sven | A stale stock edit is surfaced, and the quantity after resolution accounts for both the order and the delivery. |
| Manage the catalog | Prepare a product, publish it, then retire it after a sale | Klara | The draft stays out of the shop until ready. The retired product disappears from the shop and earlier orders retain their details. |
| Onboard | Request and approve staff access | Yuna → Max → Yuna | Yuna understands the approval step and cannot see orders while pending. After approval, Yuna can sign in and open the staff board. |

[Latest run notes](PERSONAS.md#ridgeline-story-run)

## Fader

Start at Discover with the seeded previews, including **Overdrive** by Nova Vale. Use a WAV or MP3 you have permission to upload and disposable invalid fixtures for rejection checks. Keep the same anonymous session for returning-listener stories and a separate fresh session for the ownership check. For expected audio outcomes, capture the actual demo tab output with timestamps as described in the [persona guide](PERSONAS.md).

| Activity | Story | Personas | Expected result |
| --- | --- | --- | --- |
| Discover | Find a track using a genre or a misspelled name | Mika | The intended tracks are identifiable in search results. Record which queries work and how the UI helps when a query returns nothing. |
| Listen | **Start a track and browse to its artist while it plays** | Mika | The same track stays audible without restarting during navigation. Pause silences it, seek changes the audible position, and skip starts the track named in the player. Capture from before play through all three controls. |
| Use the player muted | Identify the track and control playback by visible feedback | Mika with Nadia | The track title, progress and play or pause state are clear in time to make the next decision. The keyboard can reach and operate player controls with visible focus. |
| Collect | **Build and edit a playlist with a repeated track** | Tessa | Both entries can be reordered by drag or buttons. Removing one leaves the other. The new name and order survive a reload. Shuffle starts a track from the playlist and the player identifies it. Capture the start of playback in the sound-enabled pass. |
| Return | Like tracks and replay a recent track | Dario | The likes are still available in the same session, and History lists each track once by most recent playback. |
| Recover | Delete a playlist by mistake | Dario | The playlist is removed while its tracks stay in the shared catalog. Record whether the UI offered a warning or a way to recover it. |
| Contribute | **Upload a track to an existing release and play it** | Lina | The new track appears on the selected release and the uploaded recording is audible when played. Missing fields, unsupported formats and files over 20 MB produce usable feedback and leave the catalog intact. |
| Recover a lookup | Check History before starting any track | Dario in a new session | The page explains that there is no play history yet and provides a way to discover tracks. After playback, history shows the track. |
| Check library access | Open the catalog in a fresh session after saving a playlist | Tessa, Dario | The public catalog is still available. Personal playlists, likes and history from the other session are absent. |
