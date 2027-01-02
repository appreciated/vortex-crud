# Personas

Automated tests show whether something works. A persona shows whether it makes sense: somebody with a goal, a role and no knowledge of the configuration uses the demo and says where they get stuck.

Repeat a run after larger changes to a demo or to core. An AI agent can do it alone.

Use the [demo story maps](STORY_MAPS.md) to choose focused journeys and track coverage. The persona goals below also work as open-ended exploration prompts.

## Target audience & guardrails

Stay within these agreed boundaries so runs focus on real users and never waste time on unsupported environments:

- **In scope — Demos:** All five PostgreSQL demos (`relayboard`, `slotwell`, `mergeyard`, `ridgeline`, `fader`).
- **In scope — Devices & viewports:**
  - Desktop / laptop (`1440×900` or `1920×1080`)
  - Ultrawide (`2560×1080+`)
  - Tablet (`820×1180` portrait and `1180×820` landscape, touch)
  - Smartphone (`390×844`, touch)
- **In scope — Input & accessibility:** Mouse + keyboard on desktop, touch on smartphone and tablet, keyboard-only navigation (`Tab`, `Shift+Tab`, `Enter`, `Space`, `Escape`, visible focus rings, no keyboard traps), and screen-reader / ARIA labels & color contrast.
- **In scope — Languages & time zones:** English (`en-US`, `America/New_York`), German (`de-DE`, `Europe/Berlin`), plus fallback to English for unsupported browser locales (e.g., `fr-FR`).
- **Out of scope:**
  - `jpa-sqlite-example` and `jooq-sqlite-example` (developer reference showcases, not end-user demos)
  - Small HD-ready laptop displays (`1366×768`)
  - Legacy browsers (modern Chromium desktop and mobile browsers only)

## How to run

1. **Start the demo in isolation**, with its own disposable database so nobody's data changes. For Mergeyard and Fader, also run from a disposable working directory so local Git repositories and uploads stay isolated. Start Mailpit (`sh ./gradlew mailpit`) when testing flows that send email. Drop the database and delete the temporary directory afterwards.
   ```bash
   podman exec vortex-forge-postgres psql -U postgres -c "create database relayboard_persona"
   sh ./gradlew :examples:relayboard:bootJar
   SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:54320/relayboard_persona SERVER_PORT=18090 \
     java -jar examples/relayboard/build/libs/relayboard-1.0.0-SNAPSHOT.jar
   ```
2. **Make the conditions unfriendly within the guardrails.** German, `1440×900` (smallest in-scope desktop viewport), visible scroll bars (Playwright hides them unless it ignores the default argument `--hide-scrollbars`), a few hundred records, long titles, entries that are overdue and many for the same user. Repeat the most important paths across the other in-scope viewports (`390×844`, `820×1180` / `1180×820`, `2560×1080+`) and with keyboard-only navigation.
3. **Follow the goal from the user's starting point.** Start at the public landing page, the first page after sign-in, or a link the persona received as part of the story. Record a direct address used to get past a dead end as assistance. Use the other interfaces only where the story calls for them, such as an API access check.
4. **Look at a picture of every step** and answer as the persona:
   - Do I know what to do next?
   - What is missing for my decision, and what doesn't concern me?
   - Did my click or keystroke do what I expected?
   - Who would change this field, and does it belong here?
   - Can I undo a mistake?
5. **Report before changing anything.** List the findings per persona, with those that block the goal first. Separate what was observed from what is a guess. Note whether the cause is in the demo or in core, and look for the same problem in the other demos.
6. **Triage ruthlessly, and fix in core first.** Not every finding needs to be fixed — you can't make everybody happy. Prioritize blockers and real friction; mark low-impact nitpicks or changes that would bloat the API as deferred or won't-fix. When a finding is worth fixing and reveals awkward defaults, missing adaptability, or recurring UX/accessibility friction, improve or extend **core** first so every demo and downstream app benefits. Keep changes in a demo only when they are strictly domain-specific business rules or copy.

The password of all accounts is `password`, except for passwords that a persona sets.

## Habits for every demo

These people have no goals of their own. Each repeats the most important goal of a demo in their own way, because a path that works for a careful person at a desk can still fail for them.

| Persona | How they work | What to look for |
| --- | --- | --- |
| **Toni**, clumsy | Presses F5 in the middle of a form, goes back by accident, clicks twice, closes a dialog next to its edge, drops a card in the wrong column, presses Enter too early | Is the input still there, or was there a warning? Was anything saved twice? Can the mistake be undone? |
| **Mila**, always on a smartphone | 390×844 with touch, never sees a larger screen, types with one thumb while walking | Is everything reachable without hovering or scrolling sideways? Are targets large enough? Does the keyboard cover the input or the button to save? |
| **Sam**, always on a tablet | 820×1180 and 1180×820 with touch, turns the device in the middle of a form | Does the layout use the space in both directions? Does the menu leave enough room? Does dragging work with a finger, and is the input still there after turning? |
| **Kai**, on an ultrawide monitor | 2560×1080+ desktop window, keeps the browser maximized | Do forms, cards, tables, dialogs and docked panels keep readable widths and proportions instead of stretching awkwardly across the whole screen? |
| **Nadia**, keyboard-only & assistive tech | Uses only `Tab`, `Shift+Tab`, `Enter`, `Space` and `Escape`; inspects ARIA names, roles, landmarks and contrast | Can every action be reached and triggered without a mouse? Is focus always visible, trapped inside open dialogs and restored on close? Are icon buttons, inputs and regions labeled in the active language with sufficient contrast? |

## One person per language and time zone

There is one persona for each language that the demos support. Add another one together with the text files of a new language. They open every page, form, dialog, notification and email of a demo, because a missing translation rarely shows on the main path.

| Persona | Browser | What to look for |
| --- | --- | --- |
| **Grace**, speaks only English | `en-US`, `America/New_York` | Is any text German or a key such as `!{route.title}!`? Are dates and numbers in the English format, such as Mar 1, 2025 and 1,234.50? Does everything that just happened show the current time in New York? |
| **Anton**, speaks only German | `de-DE`, `Europe/Berlin` | Is any text English, also in messages, calendars, editors and the empty state of a list? Does longer text still fit? Are dates and numbers in the German format, such as 01.03.2025 and 1.234,50? |

Open each page in all languages and compare the visible texts. Whatever stays the same is either data, a name or not translated. Also open a demo once with a browser in a language it does not support, which should show English.

For the time zones, create a record with both of them at the same moment, and compare its time in the list, form, comments, history, notifications and emails. A day without a time, such as a due date, must be the same day for both. Appointments take place at the location of the company, so they keep its time and say so.

## Relayboard

| Persona | Account | Goals |
| --- | --- | --- |
| **Jonas**, developer | `john@doe.com` | Find out what to start with today, start that task, book two hours, comment, hand it over for review. Open a task from a notification |
| **Erika**, project lead | `erika@musterfrau.de` | See what is overdue and who has too much to do, give a task to somebody else, plan the next sprint |
| **Sabine**, client who may only read | Create a user with the role `viewer` | Find out whether the project finishes in time and what is delayed. Should see no settings and no other users |
| **Max**, administrator | `max@mustermann.de` | Create an account for the new colleague Lena, give her a role and a project. Lena signs in and finds her first task |
| **Yuna**, not registered | None | Create an account, find out why it can't be used yet, and sign in once Max has unlocked it |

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

| Persona | Account | Goals |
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

| Persona | Account | Goals |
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

| Persona | Account | Goals |
| --- | --- | --- |
| **Ida**, shopper | None | Find a tent for the weekend on a phone, choose its options, pick it up at the station, cancel the order |
| **Noah**, comparison shopper | None | Filter by category, search by color, sort by price, save several items to compare later, adjust quantities in the cart, and return in another tab to see that cart and orders are kept |
| **Sven**, shopper with a declined card | None | Try to buy an item with limited stock, recover from a declined test card without losing the cart, switch to paying at pickup, and follow the order via the link in the email. Also see what happens when another shopper claims the last piece first |
| **Max**, store staff | `max@mustermann.de` | Start the morning: see which orders have to be ready today, move an order to **Ready for pickup** (triggering the email) and **Picked up**, cancel one and verify stock returns. Approve the account of a new colleague under **Accounts** |
| **Klara**, merchandiser | `max@mustermann.de` | Check **Low stock** and record a delivery without overwriting a concurrent order, create a new product with photos and size options before showing it in the shop, and take a previously ordered product out of the shop when it cannot be deleted |
| **Yuna**, new colleague, not registered | None | Create an account, understand that a colleague has to approve it, and sign in afterwards. Must see no orders before |

Findings of the run on 2027-01-02:

- [x] Core + demo: on a 390×844 phone, `/checkout` overflowed sideways by 30 px, clipping the stepper, the "Continue" button and the item price
- [x] Navigating from a scrolled shop grid to a product page on a phone kept the previous scroll position
- [x] Pickup location options stayed in English in a German browser
- [ ] Seeded product descriptions, colors and USD price format stay in English

## Fader

| Persona | Account | Goals |
| --- | --- | --- |
| **Mika**, casual listener | None | Browse Discover, play a track, follow the artist to their page while playback continues, pause, seek and skip in the bottom bar, and find a song with a misspelled name or by genre |
| **Tessa**, playlist curator | None | Build a playlist across several artists, add the same track twice, reorder entries by dragging and with the arrow buttons, remove only one occurrence, rename the playlist, play it with **Shuffle**, and reload to check it stays |
| **Dario**, returning listener | None | Like tracks and find them under **Liked tracks**, check **History** to replay recent tracks without duplicates, delete a playlist by accident and see whether the catalog stays intact and whether it can be recovered |
| **Lina**, indie musician | None | Upload a new WAV or MP3 track to a release, test missing fields, wrong file types and oversized files, and play the uploaded track from the release page |

Findings of the run on 2027-01-02:

- [x] Opening **History** (`/library?view=history`) before playing anything fell back to showing "All tracks" instead of an empty state
- [x] Search did not forgive typos (such as `Overdrve` for `Overdrive`); added PostgreSQL `pg_trgm` fuzzy matching
- [x] Upload dialog showed English Vaadin upload text (`Upload File...`, `Drop file here`) in German, and both Upload and New Playlist dialogs lacked a Cancel button
- [x] On a 390×844 phone, the search input pushed the Upload button off-screen and the horizontal nav showed a scrollbar
- [x] Empty playlist's "Browse library" link was styled as plain unstyled text
- [ ] Deleting a playlist has no undo/trash recovery
