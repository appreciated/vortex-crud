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

### Declined-payment pilot for Sven

Ran on 2027-01-02 at revision `a6f2deccc6d741588d7a1ab99ff1dea82b306511`. Sven started as a guest with an empty cart in a freshly seeded PostgreSQL database and one Meadow 2P Tent in stock (Moss, 2 person, $269.00). The only added data came from the storefront and checkout. See the [Ridgeline entry points and fixture](STORY_MAPS.md#ridgeline).

The pilot used the production-mode jar with Java 25.0.5.1, Mailpit and Playwright 1.66.1 with headless Chromium 161.0.8219.4 on Windows. The requested and measured desktop viewport was 1440 × 900 CSS pixels, with 1440 × 900 PNGs at scale 1. Chromium requested `en-US` and `America/New_York`. The app displayed English (`en`), and the browser reported the requested zone while the JVM used `Europe/Berlin`. A preflight screenshot showed the rendered storefront. The run used scripted browser clicks and form input. Read-only SQL and Mailpit queries corroborated the results. The actual emailed link was opened in a separate context with no prior cookies.

| Outcome | What Sven encountered | Evidence |
| --- | --- | --- |
| **Finding** | After Sven went back, chose **Pay at pickup** and returned to Review, the old message still said to go back and change payment. Review showed both the corrected payment method and the stale refusal, which could send Sven back again. The payment listener updates the review label, and the checkout retains the previous feedback text. [CheckoutView.java](../examples/ridgeline/src/main/java/com/github/appreciated/vortex_forge/demo/shopping/CheckoutView.java#L135) | `04-retry-review.png` |
| **Passed** | After the refused card, Review told Sven how to recover and **Back** was usable. The payment choices reopened and the entered name and email were still present. Stock stayed at one, the cart kept its one item, there were zero order and order-line rows, and Mailpit held zero messages for Sven. | `01-review-before-decline.png`, `02-declined-and-back-ready.png`, `03-payment-options-restored.png`, `shopper.zip`, `observations.txt` |
| **Passed** | The retry showed **Order placed**. Stock went from one to zero, the cart emptied, and exactly one order with one line and one confirmation email appeared. The link reopened that order after reload in the fresh context, showing **Placed**, one tent for $269.00, Riverfront store, **Pay at pickup**, and an enabled **Cancel order** as the next available action. | `05-order-placed.png`, `06-confirmation-redacted.txt`, `07-fresh-context-receipt.png`, `observations.txt` |

Manual discovery, keyboard and screen-reader use, other viewports and locales, and timing against a performance budget remain unverified. Only this recovery story was run. Cancellation, the staff handoff, the last-unit race and the other stories were outside this pilot.

#### Reproduce the pilot

1. Follow [Launch a disposable demo](#launch-a-disposable-demo) with `$demo = 'ridgeline'` and `$port = 18090`. Use a fresh database and a unique `example.org` email address for each run. Set `-Duser.timezone=Europe/Berlin` before `-jar` to match the pilot. Use the [capture commands](#capture-and-evaluate) with `--viewport-size '1440,900' --lang en-US --timezone America/New_York`. For the preflight screenshot, wait for `text=Meadow 2P Tent` at the demo root and open the result before continuing.
2. In a new guest context, open `http://localhost:18090/`. Choose **Meadow 2P Tent**, **Add to cart**, **Cart**, then **Checkout**. Keep **Riverfront store**, continue, enter a name and the run's email, and choose **Test card that is declined**. Capture Review before submission. Select **Place demo order** and capture the message, cart count and **Back** availability.
3. Use **Back** to return to Payment, and go back once more to verify the retained contact fields. Return to Payment, choose **Pay at pickup**, and capture Review before retrying. Submit and capture **Order placed**.
4. Search the local Mailpit inbox at `http://localhost:54326` for the run's address. Check it after the refusal and again after the successful retry. Open the confirmation's actual link in a new browser context, compare the order number and details, then reload and check that **Cancel order** remains available. Use a screenshot for the receipt and redact the token from any saved email excerpt.
5. To corroborate storage, run this query from PowerShell with the disposable database name captured in `$db`. Run it before submitting, after the refusal and after the retry. Columns show stock, cart lines, cart quantity, orders and order lines.

   ```powershell
   podman exec vortex-forge-postgres psql -U postgres -d $db -At -c @'
   SELECT stock, (SELECT count(*) FROM cart_line), (SELECT coalesce(sum(quantity), 0) FROM cart_line),
          (SELECT count(*) FROM purchase), (SELECT count(*) FROM purchase_line)
   FROM sku JOIN product ON sku.product_id = product.id
   WHERE product.name = 'Meadow 2P Tent' AND sku.variant = '2 person';
   '@
   ```

Raw evidence is local and Git-ignored under `build/persona/evidence/ridgeline-decline-20270102-8be3/`. Anyone with access to that workspace can open the PNGs, redacted email and timestamped observations, or use Playwright's `show-trace` on `shopper.zip`. Keep the raw trace local because browser traces can include session data. The local folder also contains the Java runner. A standalone runner using Playwright's Java assertions needs the cached `org.opentest4j/opentest4j` jar on the classpath in addition to the CLI jars. The run used the installed Chromium and required permission to launch it outside the workspace sandbox.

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
