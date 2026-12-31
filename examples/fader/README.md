# Fader

<img src="src/main/resources/static/logo.png" width="72" alt="Fader logo">

A music library built with Vortex Forge, Vaadin, jOOQ and PostgreSQL. Discover four fictional artists, play an original instrumental preview, then browse the catalog while the player keeps running.

![Discover with featured track, four releases and the persistent player](../../img/screenshot-fader.png)

## Run locally

The database runs in a PostgreSQL container that Gradle starts with Podman or Docker. From the repository root with Java 25, run `./gradlew :examples:fader:bootRun` and open [Fader](http://localhost:8084/). Use `gradlew.bat` on Windows.

## Try it

1. Play **Overdrive**, then follow **Nova Vale** to the artist page. Use the bottom bar to pause, seek or skip.
2. Search for **Quartet** and press Enter. Artist, album and track results have separate sections. Genre searches also work.
3. Like a track and open **Liked tracks**. **History** lists distinct tracks in order of last playback.
4. Use **+** beside a track to create a playlist. Add the same track twice, reorder entries by dragging or using the arrows, and remove one occurrence. Rename or delete the playlist, or play it with **Shuffle**. The catalog stays intact.
5. Choose **Upload**, name a track and select a release before choosing a WAV or MP3 up to 20 MB. Use recordings you have permission to share.

![Artist page with release and track actions](../../img/screenshot-fader-artist.png)

![Playlist with buttons to play, shuffle, rename and reorder](../../img/screenshot-fader-playlist.png)

## How it works

- `PageRoute` composes the discover sections. The library uses query parameters for shareable catalog views.
- `MusicShell` is a UI-scoped router layout. The player and current queue belong to that browser tab. Starting playback takes a snapshot of the displayed list.
- `MusicCatalog` configures the datastores. The playlist service checks ownership and moves an occurrence by ID. When positions need to be renumbered, the changes commit together.
- The four 24-second previews and the cover art were generated for this demo. They are bundled locally.

## Demo boundaries

The shared catalog lives in PostgreSQL and uploaded files live in `uploads/audio`. Likes, playlists and history are keyed to an anonymous server session. Reloading within that session preserves them. There is no account recovery after the session expires. Visitors can upload to the catalog. Run it in a trusted environment.

To regenerate the screenshots, run `./gradlew -DcaptureScreenshots=true :examples:fader:test --tests '*ReadmeScreenshotCaptureTest'` with Playwright Chromium installed.
