# Personas

Automated tests verify behavior. Persona runs reveal whether someone with a goal and no knowledge of the internals can understand the interface, make a decision and recover from a mistake. Use the [story maps](STORY_MAPS.md) to choose journeys and check coverage.

## Guardrails

| Area | Scope |
| --- | --- |
| Audience | Guest shoppers, listeners and booking customers, plus the staff, contributors, viewers and administrators in the five PostgreSQL demos below. The SQLite examples are developer references. |
| Browser and display | Modern Chromium on desktop and mobile. Use desktop at 1440×900 or 1920×1080, a maximized ultrawide at 2560×1080 or wider, tablet at 820×1180 and 1180×820, and phone at 390×844. Exclude 1366×768 and legacy browsers. Record the viewport in CSS pixels and whether the device was emulated. |
| Input and accessibility | Mouse and keyboard on desktop, touch on tablet and phone, keyboard-only navigation, visible focus, accessible names and roles, and color contrast. Record the reader and version if you exercise a screen reader. Browser emulation covers layout and basic touch interactions. Use a touch device for findings about the on-screen keyboard or physical gestures. |
| Locale and time | English with `en-US` and `America/New_York`, German with `de-DE` and `Europe/Berlin`, and English fallback with an unsupported locale such as `fr-FR`. Record browser and server zones. Compare date-only values across sessions. Slotwell shows appointments in the service's displayed server time zone. |
| Critical journeys | Task and review handoffs, booking and tenant isolation, repository permissions and release workflow, checkout and stock consistency, catalog playback and session-scoped libraries. Watch for repeated submissions, stale state, and feedback that arrives too late to make the next decision. Use the [performance benchmarks](../performance-test/README.md) for measured scale checks. |
| Exclusions | Production accounts and data, debug shortcuts as ordinary user entry points, real payments, and external services outside a selected demo mode. Vortex Forge generates no sound or audio cues. Fader plays bundled or uploaded tracks. Exercise its visible controls muted for accessibility and enable sound for playback stories. |

When network delays affect a web journey, repeat it in a fresh context with browser throttling. Record latency, downlink and uplink, time until the next usable action, and feedback while waiting.

## Inspect the project before setting up tools

For each run, read the affected demo README and check the route or view, role and permission configuration, seed migrations, locale bundles and build tasks at the revision under test. Check the [developer guide](../DEV_README.md), [architecture decisions](adr/README.md), [existing test helpers](../test/README.md), and the affected demo's tests for reusable fixtures and capture. Trace the story from its normal entry point to the implementation. Record the files that confirm the feature and mode exist and that the persona can reach them. If a missing guardrail would change the scope, propose a default and wait for confirmation before setting up the affected run.

Write down what the persona must perceive, decide or do. Reuse an existing tool that can observe that outcome. Set up another tool or a reusable capture helper only after identifying a concrete gap for an in-scope story. For example, check the player and its media sources before planning audio capture. A form, notification or state transition can usually be checked in the browser. Confirm that the tool captures the needed signal in a short run before doing the full story.

## Launch a disposable demo

From the repository root with Java 25 and the local Podman-managed PostgreSQL server, run the following in PowerShell. Substitute `docker` for `podman` if Gradle uses Docker. On Unix, use `sh ./gradlew` and pass the same application arguments to `java -jar` from a fresh working directory. The jar name below uses the project's default version.

```powershell
$demo = 'fader' # relayboard, slotwell, mergeyard, ridgeline or fader
$port = 18090
$tag = [guid]::NewGuid().ToString('N').Substring(0, 8)
$db = "persona_${demo}_${tag}"
.\gradlew.bat postgres ":examples:${demo}:bootJar"
if ($LASTEXITCODE) { throw 'Demo build failed' }
$jar = (Resolve-Path "examples/$demo/build/libs/$demo-1.0.0-SNAPSHOT.jar").Path
$run = New-Item -ItemType Directory -Path "build/persona/$demo-$tag" -Force
$origin = "http://localhost:$port"
$extra = @()
if ($demo -in @('slotwell', 'ridgeline')) {
    .\gradlew.bat mailpit
    if ($LASTEXITCODE) { throw 'Mailpit failed to start' }
    $extra = @("--$demo.public-url=$origin", '--spring.mail.host=127.0.0.1', '--spring.mail.port=54325')
}
podman exec vortex-forge-postgres createdb -U postgres $db
if ($LASTEXITCODE) { throw 'Disposable database could not be created' }
Push-Location $run.FullName
try {
    java -jar $jar --server.address=127.0.0.1 "--server.port=$port" `
        "--spring.datasource.url=jdbc:postgresql://127.0.0.1:54320/$db" --vaadin.launch-browser=false @extra
} finally {
    Pop-Location
}
```

Liquibase seeds the new database at startup. The Gradle build uses its configured code generation database. For `POSTGRES_HOST`, use an authorized test server and adapt the JDBC URL and database creation commands. Run each demo in its own directory so Mergeyard's Git repositories and Fader's uploads stay with the fixture. Add scenario data through the UI or use a documented test fixture. Record what you added and how to recreate it. The listed local demo accounts use `password` unless the story sets a new password. Mergeyard's optional local Keycloak accounts have their own credentials.

Start from the public landing page, the first signed-in page, or a link the persona was given. [Demo entry points](STORY_MAPS.md) distinguish guest, staff and integration stories. Read booking, invitation and order emails at `http://localhost:54326` using an address unique to the run. Open the received link in the intended session. Use separate browser contexts or profiles for different users, tenants, anonymous shoppers or independent listeners. Two tabs in one profile are for stories that deliberately share cookies. Use the API or Git client only in a story that calls for that surface. Record debug commands, unexplained direct URLs or assistance used to complete an ordinary journey.

After exporting evidence, close the test browser contexts and stop the app with Ctrl+C. Drop the exact database created above with `podman exec vortex-forge-postgres dropdb -U postgres $db`. Remove the disposable run directory after moving the evidence you need. Preview the exact directory first with `Remove-Item -LiteralPath $run.FullName -Recurse -WhatIf`, then repeat without `-WhatIf` once verified. Leave shared PostgreSQL and Mailpit containers running and retain unrelated messages.

## Capture and evaluate

Use a fresh evidence folder per run, such as `build/persona/evidence/<run-id>`. Keep fixture credentials, API keys, and private booking or order links out of shared captures.

| Question | Evidence |
| --- | --- |
| Can the persona understand and recover? | Read live labels, values, names and roles in Chromium DevTools or Playwright. Trigger validation through the UI. Record when feedback appears, what input is preserved, and whether the corrected submission succeeds. |
| Can the persona see what matters? | Capture the rendered viewport at the selected locale, input and scale. Use DevTools **Capture screenshot** or Playwright's screenshot command. Open the image and look for clipping, visible focus, contrast and whether important states are distinguishable without color. Use DevTools vision emulation for a targeted color distinction check and record the filter. |
| Does the action persist or reach someone else? | Capture the before and after state in both sessions, reload or re-open where relevant, and record the timestamp of related mail or notifications. Use a Playwright trace, network log or saved-state check to investigate a discrepancy. |
| Is the timing apparent? | Record a frame sequence or synchronized screen capture from before the action through the next decision. Use timestamps to compare the action and the visible response. |
| Is Fader playback audible and synchronized? | For playback stories, use a headed Chromium session with audio enabled and an available tab or system-output recorder. Capture the application's output and video or align separate recordings by timestamp. Compare play, navigation, pause, seek and skip with the audible output. |

Use the [shared Playwright tests](../ui-test-base/README.md) for behavior and the test module's failure traces under `build/traces` within the relevant module. For an isolated manual capture, the following uses the project's existing Java Playwright dependency, fetched by Gradle when running the demo tests. Run from the repository root in a second PowerShell session with Java 25. Set the origin and output directory for the run.

```powershell
$cache = "${env:USERPROFILE}/.gradle/caches/modules-2/files-2.1"
if ($env:GRADLE_USER_HOME) { $cache = "$env:GRADLE_USER_HOME/caches/modules-2/files-2.1" }
$version = ((Select-String '^playwright = "([^"]+)"' gradle/libs.versions.toml).Matches.Groups)[1].Value
$jars = Get-ChildItem "$cache/com.microsoft.playwright/*/$version","$cache/com.google.code.gson/gson" -Recurse -Filter '*.jar' |
    Where-Object { $_.Name -notmatch '-sources|-javadoc' }
$pw = $jars.FullName -join [IO.Path]::PathSeparator
# Run install only if the matching Chromium build is absent.
java -cp $pw com.microsoft.playwright.CLI install chromium
java -cp $pw com.microsoft.playwright.CLI codegen --viewport-size '1440,900' --lang de-DE --timezone Europe/Berlin http://localhost:18090/
# Fader guest preflight. Wait for rendered catalog content before capturing.
New-Item -ItemType Directory -Force build/persona/evidence/preflight
java -cp $pw com.microsoft.playwright.CLI screenshot --viewport-size '1440,900' --lang de-DE --timezone Europe/Berlin `
    --wait-for-selector 'text=Overdrive' http://localhost:18090/ build/persona/evidence/preflight/fader-discover.png
# For a saved trace, substitute its actual path.
java -cp $pw com.microsoft.playwright.CLI show-trace build/traces/story.zip
```

For scripted passes, set Playwright's viewport, locale and zone on each context. Use `setHasTouch(true)` and `setIsMobile(true)` for mobile emulation and omit the default `--hide-scrollbars` launch argument when checking scrollbars. Try one interaction before the story and reopen the resulting screenshot or trace to check that it contains the relevant content. Compare the rendered result with the structured UI if they disagree. Try Chromium DevTools or the existing browser runner if one method fails. Complete independent checks and mark dependent conclusions unverified with the missing evidence.

For Fader, preflight the recorder with a short play-and-pause clip of a bundled preview. Replay the clip through an audio-capable tool or reviewer and confirm it contains music and the expected silence. Keep microphone and unrelated app audio out of the capture. A Playwright screenshot, trace or video without audio can support visible player-state claims. Record the sound-enabled pass separately from the muted controls pass. Capture enough of a track and its transitions to describe any relevant change in texture, pace, level, overlap or silence. Measure action-to-audio delay when a discrepancy affects listening or control. If no available tool can inspect the audio, retain any recording and mark audibility and continuity unverified.

| Clip time | Visible action and state | Audible output | What the listener needs to perceive | Evidence reference |
| --- | --- | --- | --- | --- |
| offset or range | action and next visible state | heard change or silence | decision or expected feedback | file and timestamp |

## Conditions and modifiers

Apply these to a role in the story maps. Start with typical data, then select awkward states relevant to the story, such as long German labels, empty libraries or lists, crowded boards, overdue tasks, the last unit in stock or an interrupted session.

| Persona | Conditions | What to check |
| --- | --- | --- |
| **Toni**, hurried user | Skips explanatory text, clicks twice, presses Enter early, cancels, goes back or reloads during a form | Is unsaved input preserved or is there a warning? Do repeated actions produce a single submission? Can Toni recover from a bad move? |
| **Mila**, phone user | 390×844, touch | Can Mila find and use essential controls without hovering? Are targets usable, and can the form be completed with the keyboard open? |
| **Sam**, tablet user | 820×1180 and 1180×820, touch | Does rotating mid-form preserve input? Can Sam use card controls and drag where supported? |
| **Kai**, ultrawide user | Maximized browser at 2560×1080 or wider | Are forms, tables and docked panels readable? Do dialogs and actions stay in a useful part of the window? |
| **Nadia**, keyboard and assistive technology user | Tab, Shift+Tab, Enter, Space and Escape. Inspect accessible names, roles and landmarks, and exercise a screen reader when available | Can Nadia reach actions, see focus, finish a dialog and return to its trigger? Are important states conveyed in text or other visible cues and announced when the story requires it? |
| **Grace**, English speaker | `en-US`, `America/New_York` | Are labels, errors and emails understandable? Do numbers and dates use English conventions? |
| **Anton**, German speaker | `de-DE`, `Europe/Berlin` | Do translated controls, errors and mail fit and make sense? Are dates and numbers formatted for German? |

Compare matching pages, forms and notifications across locales. Check unsupported locale fallback once per affected demo. Compare the same event across both zones, including comments, calendar or history and mail when present. Record visible zone labels and keep date-only and location-specific times separate from instants.

## Report by persona

Lead with blockers. For each story, record commit, starting fixture and added data, persona and role, browser and app settings, capture method, and outcome as **completed**, **assisted**, **blocked**, or **unverified**. Ask whether the persona knows what to do next, has enough information to choose, sees controls appropriate to their role, receives feedback in time, and can recover. For each finding, separate the observed behavior from its effect on the persona and any suspected cause. Link the screenshot, trace, mail excerpt or clip timestamp. Name the missing tool or evidence for unverified checks.

Say whether the issue appears local or shared. Report before editing code unless fixes are already authorized. Prioritize blockers and recurring friction. Fix shared defaults and access or usability problems in core when the evidence points there. Keep domain-specific changes in their demo. The entries below retain the results of earlier runs.

The 2027-01-02 Relayboard, Slotwell, Mergeyard and Fader runs used revision `59ee4a73a`, disposable PostgreSQL seeds, and scripted Playwright Chromium 161 on Windows at 1440 × 900. Slotwell phone stories used 390 × 844 touch emulation and local Mailpit. The browser requested `en-US` and `America/New_York`, and the apps displayed English. Slow runs used 150 ms latency and 1.6/0.75 Mb/s. Screenshots, traces, runners and Fader audio captures are local under `build/persona/evidence/remaining-20270102-24cb/`. Other device and locale combinations were outside this run.

## Relayboard

| Persona | Starting account or session | Goals |
| --- | --- | --- |
| **Jonas**, developer | `john@doe.com` | Find out what to start with today, start that task, book two hours, comment, hand it over for review. Open a task from a notification |
| **Erika**, project lead | `erika@musterfrau.de` | See what is overdue and who has too much to do, give a task to somebody else, plan the next sprint |
| **Sabine**, client who may only read | Create a user with the role `viewer` | Find out whether the project finishes in time and what is delayed. Should see no settings and no other users |
| **Max**, administrator | `max@mustermann.de` | Create an account for the new colleague Lena, give her a role and a project. Lena signs in and finds her first task |
| **Yuna**, not registered | None | Create an account, find out why it can't be used yet, and sign in once Max has unlocked it |
| **Lena**, new developer | Account provisioned by Max | Sign in and discover the first assigned task |

Findings of the run on 2027-01-01. Jonas and Max repeated their goals after the first three were fixed:

- [x] Jonas can't change his tasks in **My Tasks**, only in the project
- [x] Nothing links to the users. Lena can't sign in, because the form has neither roles nor a way to unlock her account
- [x] Max can only choose the roles of a new user after saving and opening the user again. Until then the field is grayed out without an explanation
- [x] Notifications don't open what they are about
- [x] Cards on the board show neither due date, priority nor project
- [x] **Overdue** on the project page opens all tasks. **Needs attention** lists only blocked ones and not who is responsible
- [x] The progress of a project is set by hand and doesn't follow its tasks
- [x] Sabine sees **Edit project** and the workflow
- [x] Sabine starts on an empty board without an explanation
- [x] Upcoming milestones are in the past without a hint that they are late
- [x] The search lists the same task once for each page that shows it
- [x] The project page shows status and priority in English when the language is German
- [x] Core: the menu scrolls sideways by a few pixels

Found by Toni, Mila and Sam on the same day, all in core:

- [x] F5 discards the input of a form without a warning, on a page and in a dialog. Going back inside the application does warn
- [x] Escape and a click next to the dialog discard the input of a new record without a warning
- [x] After staying on a form with unsaved changes, the menu and the back button do nothing
- [x] On a narrow screen, a form that docks on wide ones never showed a dialog on top of it, such as a question before deleting
- [x] The message about invalid input is partly in English: "Validation has failed for some fields"
- [x] A page without access is empty, or only says "Could not navigate to", without a way back
- [x] On a smartphone the board starts with an empty first column, and only the edge of the next one hints that there is more

What worked: a double click on **Save** creates one record, turning a tablet keeps the input, and nothing but boards and tables scrolls sideways on a smartphone. Not tried yet: dragging cards with a finger and the keyboard covering inputs.

Found by Grace and Anton on 2027-01-02, all in core. No page shows a missing key, and a French browser gets English:

- [x] Notifications show their time one hour ahead
- [x] Anton sees English in the input for comments ("Message", "Send"), the menus of the text editor, and the labels for screen readers of the menu button, the password button and the separator
- [x] An address that doesn't exist shows the English error page of Spring ("Whitelabel Error Page", 403) without a way back
- [x] Grace sees 4:35 AM at a comment but 10:35 AM in a form for the same moment. Comments and notifications use the time zone of the browser, date and time fields that of the server, and nothing says so

### Relayboard story results

| Persona and story | Result |
| --- | --- |
| Jonas · Find work | **Finding.** My Tasks started empty on the seed. After Max assigned a task, the card showed project, priority and due date. |
| Jonas · Do work | **Passed.** Started the task, logged one two-hour entry, commented and moved it to In Review. |
| Jonas · Notification | **Passed.** The assignment notification opened the matching task. |
| Jonas and Erika · Review handoff | **Passed.** Erika found the task and handoff comment in her own session. |
| Jonas with Toni · Recover an edit | **Passed.** Stay preserved the unsaved title. A repeated Save gesture left one saved task. |
| Erika · Plan releases | **Passed.** The story moved to Next release, stayed there after reopen, and Enter opened it for editing. |
| Erika · Plan delivery | **Passed.** Opened Overdue, reassigned a task and saved it to Sprint 4. |
| Sabine · Follow delivery | **Passed.** Saw progress and delayed work without the edit action or settings menu. |
| Max and Lena · Onboard | **Passed.** Max added Lena to the project. She signed in and found her first assigned task. |
| Yuna and Max · Request access | **Passed.** Yuna saw the pending-approval explanation and signed in after Max granted the developer role. |
| Jonas · Slow network | **One sample.** Sign-in through visible My Tasks took 8.4 s. |

## Slotwell

| Persona | Starting account or session | Goals |
| --- | --- | --- |
| **Nora**, customer | None | Book a free appointment on a phone, move it with the link in the email, cancel it |
| **Kim**, reception | `staff1@example.com` | Take a booking by phone while the caller waits: find the customer or create one, find a free time, book it |
| **Robin**, specialist | `manager@example.com` | See the own appointments of today, report sick for tomorrow and find out what happens to the customers |
| **Alex**, owner of another company | `admin@lindenhof.example` | Set the opening hours, add a service, and never see data of the other companies. Invite a new colleague by email |
| **Yuna**, not registered | None | Look for a way to sign up and find out that she needs an invitation. Open the one from Alex, create the account and sign in. Open the link a second time |
| **Max**, works for two companies | `max@mustermann.de` | Switch from Harbor Consulting to Lindenhof Physiotherapy and back, and always know which one is open. Is an admin in the first and a manager in the second |

Findings of the run on 2027-01-02:

- [x] Switching companies on `/load` kept showing Harbor Consulting's dashboard until navigating away
- [x] Core: the login page clipped at the top at 1366×768 when taller than the viewport, and showed a dead "Forgot password" link
- [x] Core: the navigation drawer scrolled sideways by 12 px in German with visible scrollbars; both the menu and docked forms can now be configured and drag-resized (saved in cookies)
- [x] Yuna saw no hint on `/login` that accounts are invitation-only
- [x] Dashboard numbers (`125.5`), absence dates (`Jan. 1`), and hours y-axis (`1e+1`) were not formatted cleanly in German
- [ ] Default confirmation and invitation emails are sent in English even when triggered from a German browser

### Slotwell story results

| Persona and story | Result |
| --- | --- |
| Nora · Phone booking | **Assisted.** Clicking Harbor in the directory left Nora there. Opening the listed URL worked. The phone confirmation, email and staff calendar agreed. |
| Nora · Concurrent booking | **Passed from the service URL.** One guest booked. The other saw that the time was taken and could select another. |
| Kim · Reception | **Passed.** Reused an existing customer and added a new caller within the appointment form. Both bookings appeared on the calendar. |
| Nora · Move and cancel | **Passed from the service URL.** The emailed link moved the booking and freed the old slot. Cancellation freed the new slot and sent email. |
| Robin · Schedule and sickness | **Passed.** Used My appointments, reported sick for tomorrow in a Sunday fixture, saw the affected-booking warning and confirmed the picker removed Sunday times. |
| Alex · Opening hours and service | **Passed.** Lindenhof’s picker respected the new opening time and listed the new service. Harbor was unaffected. |
| Alex and Yuna · Invitation | **Passed.** Yuna accepted Alex’s email, signed in to Lindenhof and could not reuse the link. |
| Max · Switch companies | **Passed.** The dashboard followed both switches. Invitation controls matched the Harbor admin and Lindenhof manager roles. |
| Alex · Tenant boundary | **Passed.** A seeded Harbor customer appeared to Harbor reception and was absent from Lindenhof’s customer search. |
| Nora · Slow network | **One assisted sample.** The directory attempt and opening the listed URL took 11.5 s to usable times. Confirmation appeared 0.7 s after submission. |

## Mergeyard

| Persona | Starting account or session | Goals |
| --- | --- | --- |
| **Erika**, developer | `erika@musterfrau.de` | Find the pull requests that wait for her review, review one, see why a pipeline failed |
| **John**, outside contributor | `john@doe.com` | Report a bug, follow the answer, open a pull request |
| **Max**, administrator | `max@mustermann.de` | Create a repository with labels, custom fields and a secret, and give somebody access |
| **Hanna**, release manager | `erika@musterfrau.de` | Plan the next release with a milestone, see which open issues and pull requests still block it, merge an approved pull request (and see why a draft or requested changes block a merge), and publish a release |
| **Omar**, security lead | `max@mustermann.de` | Check that a private repository stays hidden from outsiders in the UI and API, create an API key, disable the account of a departing colleague (blocking login, API and SSH), and re-enable an account with a new password |
| **Priya**, CI/CD engineer | `erika@musterfrau.de` | Find out which pipelines failed since yesterday and why, tell a flaky job from a real failure, check that a secret is set without reading it, and see what was released when |
| **Leo**, UI developer | `john@doe.com` | Pick up an issue with a screenshot, open a pull request that shows how the page looks before and after, and answer the comments of the review |
| **Yuna**, not registered | None | See what Mergeyard is before signing up, create an account, and report a first bug |

Findings of the run on 2027-01-02:

- [x] Dashboard only showed pull requests opened by the user, not ones waiting for review, and bar chart integer ticks repeated (`0, 1, 1`)
- [x] Milestones showed raw lowercase English status (`open`) in German
- [x] Pipelines list had no status/date filter bar, and repository Secrets were hidden only under repository settings
- [x] `/settings` rendered bare underlined links instead of `SettingsRoute` cards (core `SettingsRoute` now supports link-only hubs without a datastore)
- [x] Login page gave Yuna no description of what Mergeyard is before signing up
- [ ] No cross-repository pipelines view, and overdue milestones have no overdue badge or open issue count

### Mergeyard story results

| Persona and story | Result |
| --- | --- |
| Yuna · First bug | **Finding.** Signup succeeded and sign-in explained that approval was pending. Yuna could not reach issue filing. |
| John · Track a bug | **Passed.** Filed the issue and found Erika’s reply after reopening it. |
| Leo and John · Propose a change | **Finding.** Neither contributor session showed Create on the repository’s pull-request list after a Write grant. Leo’s before-and-after images remained unverified. |
| Erika and Leo · Review | **Assisted.** Max supplied the pull request. Erika requested changes, and Leo saw the decision and replied in a separate session. |
| Priya and Erika · Investigate CI | **Finding.** Both inspected runs with controlled failure and retry outcomes. The retry replaced the transient failure in the UI, so they could see the latest result but could not compare run history. |
| Hanna · Release | **Passed.** Verified the draft and requested-changes merge gates, merged after approval, checked the milestone on an open issue and published the release. |
| Priya · Version history | **Passed.** Opened a seeded release and inspected the version and publication date. |
| Max · Configure a repository | **Passed.** Created a private repository, label, custom issue field and secret. John could open the repository after the grant. |
| Priya · Check a secret | **Passed.** Identified a configured secret by name while its value stayed out of the list. |
| Omar and John · Private access | **Passed.** The private repository was visible to Omar and absent for John in both the UI and REST API. |
| Omar and John · Offboard and restore | **Partial.** Old login, session and API key were revoked. Reset restored login and left the old key invalid. John’s SSH Keys page offered no Create action, so SSH revocation remained unverified for this persona. |
| Erika and Max · Keycloak | **Passed.** Both returned from the local provider. User administration was available to Max and absent for Erika. |
| Erika · Slow network | **One sample.** Opening the seeded pull request reached Changed files in 0.5 s with the app already loaded. |

## Ridgeline

| Persona | Starting account or session | Goals |
| --- | --- | --- |
| **Ida**, shopper | None | Find a tent for the weekend on a phone, choose its options, pick it up at the station, cancel the order |
| **Noah**, comparison shopper | None | Filter by category, search by color, sort by price, save several items to compare later, adjust quantities in the cart, and return in another tab to see that cart and orders are kept |
| **Sven**, shopper with a declined card | None | Try to buy an item with limited stock, recover from a declined test card without losing the cart, switch to paying at pickup, and follow the order via the link in the email. Also see what happens when another shopper claims the last piece first |
| **Max**, store staff | `max@mustermann.de` | Start the morning: see which orders have to be ready today, move an order to **Ready for pickup** (triggering the email) and **Picked up**, cancel one and verify stock returns. Approve the account of a new colleague under **Accounts** |
| **Klara**, merchandiser | `max@mustermann.de` | Check **Low stock** and record a delivery without overwriting a concurrent order, create a new product with a catalog photo and size options before showing it in the shop, and take a previously ordered product out of the shop when it cannot be deleted |
| **Yuna**, new colleague, not registered | None | Create an account, understand that a colleague has to approve it, and sign in afterwards. Must see no orders before |

Findings of the run on 2027-01-02:

- [x] Core + demo: on a 390×844 phone, `/checkout` overflowed sideways by 30 px, clipping the stepper, the "Continue" button and the item price
- [x] Navigating from a scrolled shop grid to a product page on a phone kept the previous scroll position
- [x] Pickup location options stayed in English in a German browser
- [ ] Seeded product descriptions, colors and USD price format stay in English

### Ridgeline story run

Ran all ten stories on 2027-01-02 at `d349ae3ad`. Scripted Playwright Chromium 161 on Windows used a fresh PostgreSQL seed, Mailpit, desktop 1440 × 900 and phone touch emulation at 390 × 844. The browser requested `en-US` and `America/New_York`, the app displayed English, and the JVM used `Europe/Berlin`. See the [story map and fixtures](STORY_MAPS.md#ridgeline).

| Persona and story | Result |
| --- | --- |
| Sven · Declined payment | **Finding.** Cart, stock and contact details survived. Retry placed one order and the emailed receipt opened in a fresh session. Review still showed the old refusal after switching to **Pay at pickup**. |
| Klara · Catalog | **Finding.** The new draft saved with **Show in the shop** on while Create showed it off. Saving the switch off before adding stock kept the draft hidden. After publishing, selling and retiring it, the old receipt retained the item and price. |
| Noah · Find gear | **Passed.** Camp filter, descending price sort and Moss color search worked. The saved tent reopened in Saved. |
| Ida and Noah · Compare variants | **Passed.** The sold-out L shell was labelled and disabled. A second tab showed the changed cart quantity and then the order. |
| Ida · Station pickup | **Passed.** On the emulated phone, checkout required a pickup window and showed one tent for $269 with the chosen station and time. |
| Sven and Ida · Last unit | **Passed.** Two separate sessions submitted for one tent. One got the order and the other got a stock warning and kept its cart. |
| Max and Ida · Fulfill | **Passed.** Max dragged the dated order to Ready and Picked up. The ready email opened the receipt, which then reflected pickup. |
| Ida · Cancel | **Passed.** The emailed receipt showed cancellation after reload, removed the cancel action and returned one unit to stock. |
| Klara and Sven · Stock | **Passed.** The stale stock edit was rejected. Reopening let Klara account for both changes, from two units to three after one sale and a delivery of two. |
| Yuna and Max · Onboard | **Passed.** Pending approval was explained and staff access was blocked. Yuna reopened the staff board after Max approved her in a separate session. |
| Shopper · Slow connection | **One sample.** At 150 ms latency and 1.6/0.75 Mb/s, the catalog became usable in 6.9 s. Checkout showed loading feedback, then one receipt about 0.4 s after submission. |

Manual discovery, assistive technology and other locale and network profiles were unverified. Screenshots, traces, runners and detailed results are local to the workspace under `build/persona/evidence/ridgeline-stories-20270102-61af/`. The earlier declined-payment pilot at `a6f2deccc` found the same stale warning. Its evidence is under `build/persona/evidence/ridgeline-decline-20270102-8be3/`.

## Fader

| Persona | Starting account or session | Goals |
| --- | --- | --- |
| **Mika**, casual listener | None | Browse Discover, play a track, follow the artist to their page while playback continues, pause, seek and skip in the bottom bar, and find a song with a misspelled name or by genre |
| **Tessa**, playlist curator | None | Build a playlist across several artists, add the same track twice, reorder entries by dragging and with the arrow buttons, remove only one occurrence, rename the playlist, play it with **Shuffle**, and reload to check it stays |
| **Dario**, returning listener | Anonymous session with likes, history and a playlist | Like tracks and find them under **Liked tracks**, check **History** to replay recent tracks without duplicates, delete a playlist by accident and see whether the catalog stays intact and whether it can be recovered |
| **Lina**, indie musician | None | Upload a new WAV or MP3 track to a release, test missing fields, wrong file types and oversized files, and play the uploaded track from the release page |

Findings of the run on 2027-01-02:

- [x] Opening **History** (`/library?view=history`) before playing anything fell back to showing "All tracks" instead of an empty state
- [x] Search did not forgive typos (such as `Overdrve` for `Overdrive`); added PostgreSQL `pg_trgm` fuzzy matching
- [x] Upload dialog showed English Vaadin upload text (`Upload File...`, `Drop file here`) in German, and both Upload and New Playlist dialogs lacked a Cancel button
- [x] On a 390×844 phone, the search input pushed the Upload button off-screen and the horizontal nav showed a scrollbar
- [x] Empty playlist's "Browse library" link was styled as plain unstyled text
- [ ] Deleting a playlist has no undo/trash recovery

### Fader story results

| Persona and story | Result |
| --- | --- |
| Dario · Recover from deletion | **Finding.** Confirmation and Cancel worked. Deletion kept the tracks in the catalog and offered no undo. |
| Mika · Discover | **Passed.** The misspelled Overdrive and Jazz searches found the expected tracks. An unmatched query suggested ways to search. |
| Mika · Listen | **Passed.** Playback continued across artist navigation. Pause silenced it, seek changed position, and Next started Side Street. Tab audio and event timestamps were captured. |
| Mika with Nadia · Muted player | **Passed.** Keyboard input played, focused and paused the titled track while muted. |
| Tessa · Playlist | **Passed.** Drag and arrow reorder worked with duplicates. Removing one kept the other, rename and order survived reload, and Shuffle played a playlist track. |
| Dario · Return | **Passed.** Likes persisted after reload. History listed each track once, most recent first, and replay worked. |
| Lina · Upload | **Passed.** A bundled WAV uploaded to Afterburn and played. Empty title disabled upload, and the wrong type and oversized file showed errors. |
| Dario · Empty history | **Passed.** History started empty with Discover and Library available. After playback it showed the track. |
| Tessa and Dario · Library access | **Passed.** A fresh session saw the public catalog, empty likes and history, and Playlist unavailable at the owner’s URL. |
| Mika · Slow network | **One sample.** Play became usable in 6.9 s. Decoded playback began about 3.4 s after clicking. |
