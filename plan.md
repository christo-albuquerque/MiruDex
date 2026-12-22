# MiruDex — Build Plan

A local-only TV/movie tracker for Android. Watchloom's core tracking + search + detail pages,
TabiKado's structure and performance. No Firebase, no accounts, no Cloud Functions, no web app.
All user data lives in Room on the phone; TMDB is the only network dependency. Open source on
GitHub under the MIT licence.

- Project root: `D:\Projects\MiruDex` (new repo)
- Package: `app.mirudex` (debug: `app.mirudex.debug`)
- Android only, `minSdk 26`, `targetSdk`/`compileSdk 36`
- Licence: **MIT**, copyright © 2026 Christopher Albuquerque
- Status: batch 0 (scaffold, theme engine, shell) built 2026-12-01; batch 1 (TMDB client, key,
  search, detail) built 2026-12-02; batches 2-5 through 2026-12-06; batch 6 (Custom Lists)
  built 2026-12-06; batch 7 (CSV) and batch 8 (Home layout) built 2026-12-07; batch 9 (drag
  reordering, canon MCU list) built 2026-12-07; batch 10 (bottom-sheet detail, statuses) built
  2026-12-22; batch 11 (public release, in-app updates) built 2026-12-22.

## Decisions

| Topic | Decision |
|---|---|
| Name | **MiruDex**, package `app.mirudex`, repo `MiruDex` |
| Licence | **MIT**, public GitHub repo, README + screenshots + build steps like Watchloom |
| Firebase | None. No Auth, Firestore, Functions, FCM, App Check, analytics, crash reporting. |
| Accounts | None. Single local profile. No sign-in. |
| Layout | One Home page (TabiKado-style single activity + hand-rolled screen stack). No bottom tabs. Pushed Detail and Settings screens. |
| Top bar | Wordmark left, search pill **centre**, settings gear right. |
| Theme | **Dark only**. Theme + accent are runtime state: changing an accent in Settings recolours the app **instantly**, no Activity recreate, no restart. Light/system can be added later without re-plumbing. |
| Gestures | **No swipe actions.** Press-and-hold drag reorders lists and the titles inside a list; everything else is buttons and detail actions. |
| Rewatch | **Not implemented now.** Schema stays rewatch-friendly so it can be added without migration pain. |
| Backup & Restore | **Built (batches 5–7).** Versioned JSON export/import, CSV export/import, SAF folder for daily auto backups, Watchloom import. |
| Notifications | **Not built.** Settings shows a "Notifications" card with a disabled placeholder. |
| Lists | **Built (batches 6 and 9).** Create/rename/recolour/delete, add from a detail page, press-and-hold drag to reorder lists and their titles, part of backup. |
| Home layout | **Built (batch 8).** Sections reorder and hide in Settings; tapping a section title folds it; stored in DataStore and included in backups. |
| Import | Watchloom and MiruDex CSV built; TV Time GDPR is not planned. |
| Google Drive | Built in batch 5 as SAF folder sync (system folder picker → Google Drive folder). Not OAuth. |
| TMDB key | User-supplied in Settings. A developer key for local testing lives only in `local.properties` (git-ignored) and reaches the debug build alone. Never commit it, never hardcode it in release, never echo it. |
| Distribution | Public GitHub repo, signed release APK published by CI on every push to `main`, and sideloaded debug/release APKs over wireless ADB. No Play Store. |
| Updates | **Built (batch 11).** In-app updater reads the latest public GitHub release, verifies the SHA-256 digest and signing certificate, and installs it over the release app. No token, no account. |

## Scope

### Now (batches 0-11)
- Home page with rails, hero, search, detail, add/remove watchlist, mark watched, undo.
- Configurable Home: sections reorder and hide in Settings, tap a section title to fold it, and the
  layout survives restarts and backups.
- Local Room catalog for tracked titles so the app works offline after the first fetch.
- TMDB key management, search, trending, discover rows, where-to-watch, cast.
- Simple episode tracking: watched/unwatched, next episode, mark season, mark all before.
- Settings: appearance (accent), TMDB key, data/storage info, About with TMDB attribution, and
  Backup & Restore (JSON and CSV export/import, SAF folder, daily backups, Watchloom import).
- Stats: episodes, hours, shows, movies, last 7 days.
- Custom Lists: create, rename, recolour, delete, add from detail, press-and-hold drag to reorder
  the lists and the titles inside one, included in backup.
- CSV export/import of the whole library for spreadsheets and other apps.
- In-app updates from public GitHub releases, with automatic checks while the app is open.

### Later
- Rewatch (optional), local airing reminders, calendar view, light theme.
- Baseline profile + macrobenchmark.

### Never
Firebase anything, social features, comments, server recommendations, web app, iOS, multi-user,
push notifications.

## Architecture

```
:app            Compose UI, screen stack, AppContainer, settings, WorkManager (backup later)
:core:model     Pure Kotlin/JVM: enums, models, next-episode rules (unit-tested)
:core:data      Room, DataStore, repositories, stats queries, backup JSON later
:core:tmdb      OkHttp + kotlinx.serialization client, DTOs, throttling, TTL cache policy
:core:ui        Theme engine, poster cards, rails, episode rows, shared components
```

- **Write every file from scratch.** TabiKado is GPLv3; MiruDex is MIT, so its source, theme,
  backup code and scripts must not be copied verbatim. Follow the patterns, not the files.
- DI: hand-written `AppContainer` in `MiruDexApp` (small app, no Hilt).
- State: `ViewModel` + `StateFlow`, `collectAsStateWithLifecycle`.
- Navigation: TabiKado's `mutableStateListOf<Screen>` stack in `MiruDexRoot` with `AnimatedContent`,
  back handler, and `Home → Detail / Settings / Stats / About`. No Compose Navigation graph.
- Serialization: kotlinx.serialization. JSON only.
- HTTP: OkHttp + kotlinx.serialization. No Retrofit, no Ktor. One `TmdbClient` from `AppContainer`.
- Images: **Coil 3** (`coil-compose`, OkHttp network layer), memory + disk cache, sized requests.
- No Paging 3. Search uses hand-rolled load-more (20 results/page); local lists use Room `Flow` +
  `LIMIT`.

### Version catalog (pin latest stable at scaffold time)

```
kotlin 2.3.21, AGP 8.13.2, KSP 2.3.13, Compose BOM 2026.05.01
core-ktx 1.17.0, activity-compose 1.12.4, lifecycle 2.10.0
room 2.8.4, datastore 1.2.1, work 2.11.2 (backup later)
coroutines 1.10.2, serialization-json 1.9.0
okhttp 4.12.0, coil3 3.3.0, core-splashscreen, profileinstaller
junit4, room-testing, kotlinx-coroutines-test
```

Coil 3.6.x and OkHttp 5.x pull `androidx.compose.foundation:1.12` / compile against API 37, which
AGP 8.13.2 does not support at `compileSdk 36`. They are pinned to the last versions that build on
36 (Coil 3.3.0, OkHttp 4.12.0). Revisit when AGP supports compileSdk 37. TMDB tests use the JDK
`com.sun.net.httpserver.HttpServer` instead of MockWebServer.

Check Maven Central; do not guess patch versions. Keep `kotlin.compiler.execution.strategy=in-process`
and the 4 GB Gradle JVM args (Windows jar locks).

## Theme engine (instant, dark-only today)

The one part that must be right on day one.

- `MiruThemePrefs(val dark: Boolean = true, val accent: AccentPref = Crimson, val customAccent: Long)`
  in DataStore, exposed as `StateFlow<MiruThemePrefs>`.
- `MiruTheme(prefs) { ... }` builds the palette with `remember(prefs)`, provides `LocalMiruColors` +
  `MaterialTheme(colorScheme)`. Accent change → recomposition only.
- **Never** use `AppCompatDelegate.setDefaultNightMode` or `Activity.recreate()` for theme changes.
- Edge-to-edge: transparent system bars, light icons from Compose via `WindowInsetsControllerCompat`
  in a `SideEffect` when the palette changes. Background drawn by Compose.
- One XML theme `Theme.MiruDex`: black `windowBackground`, no action bar, only to avoid a white
  splash flash. Splash screen API with the icon on black.
- `AccentPref`: Crimson (default `0xFFE50914`), Blue, Violet, Green, Amber, Pink, Graphite, Custom
  (hue slider). Dark-only now; `dark` stays in the prefs so a future light palette is one function.
- Components read colours only from `LocalMiruColors` (`page`, `surface`, `raised`, `text`,
  `textSecondary`, `accent`, `positive`, `negative`, `divider`, `scrim`). No hardcoded colours.

```
dark: page #0A0A0A, surface #141414, raised #1F1F1F, text #FFFFFF,
      textSecondary #A3A3A3, divider #262626, positive #46D369, negative #E5484D,
      scrim black 0.55, accent = chosen
```

No backdrop blur / glass. Gradients and scrims only. That is what keeps 120 Hz scrolling cheap.

## Data model (Room, schema version 2)

Always key by `(mediaType, tmdbId)` — TMDB TV and movie ID spaces collide. Use a single `MediaType`
enum everywhere.

```
title            PK (mediaType, tmdbId)
                 title, originalTitle, tagline, posterPath, backdropPath, logoPath, overview,
                 year, releaseDate, showStatus, totalSeasons, episodeCount, runtimeMinutes,
                 rating, voteCount, genres, cast, availability, lastFetchedAt, lastAccessedAt

season           PK (mediaType, tmdbId, seasonNumber)
                 name, overview, posterPath, episodeCount, airDate, lastFetchedAt

episode          PK (mediaType, tmdbId, seasonNumber, episodeNumber)
                 title, overview, airDate (ISO date), runtimeMinutes, stillPath, episodeType

tracked          PK (mediaType, tmdbId)
                 status, addedAt, lastWatchedAt,
                 nextSeason, nextEpisode, nextAirDate      -- derived cache, see below
                 -- future: rewatchCount (add via migration when rewatch lands)

watched_episode  PK (mediaType, tmdbId, seasonNumber, episodeNumber)  watchedAt

watched_movie    PK (mediaType, tmdbId)  watchedAt

watch_event      PK id, (mediaType, tmdbId, seasonNumber?, episodeNumber?, watchedAt)
                 append-only; Recently Watched + weekly stats + streak

list             PK id, name, color, sortIndex, createdAt          -- built in batch 6
list_item        PK (listId, mediaType, tmdbId), addedAt, sortIndex
```

Indices: `tracked(status, lastWatchedAt)`, `tracked(nextAirDate)`, `episode(airDate)`,
`watch_event(watchedAt)`, `watched_episode(tmdbId)`, `list_item(listId, sortIndex)`.

Rules:

- `watched_episode` + `episode`/`title` rows are the source of truth. The `tracked.next*` columns are
  a cache written in the **same transaction** as every mark; the screens read the derived
  `NextEpisodeEngine` result, so a stale cache can never show a wrong "next" — it is recomputed from
  the watched set on every open, mark, unmark and season fetch.
- `genres`, `cast` and `availability` are delimiter-encoded text (`\u001F` records, `\u001E` fields),
  not JSON: no serialization plugin in the data module and the columns stay greppable.
- Season 0 (specials) never participates in next-episode ordering; it is listed under "Specials" in
  detail but excluded from progress.
- Every mark inserts a `watch_event`; every unmark deletes the newest matching event.
- Deleting a title cascades to seasons, episodes, watched rows, events and list items.
- `exportSchema = true` with the JSON checked in; migrations are written by hand and tested by the
  build (`1.json`, `2.json`). v2 added `title.availability` so a cached title keeps its
  where-to-watch row offline.

### Status enum

Four statuses now: `WATCHING`, `PLAN_TO_WATCH`, `PAUSED`, `COMPLETED`. Rewatch states are not
modelled until rewatch is built (a future enum addition, no schema change needed).

### Next-episode engine (`:core:model`, pure Kotlin)

Deliberately simple and derived, not a state machine:

- `order` = all episodes sorted `(season, episode)`, excluding season 0.
- `nextEpisode(order, watchedSet, today)` = the first episode that has aired and is not in
  `watchedSet`. Marking any episode, marking a season or "mark all before" all end by recomputing
  this. There is no pointer drift by construction.
- Status transitions: added → `PLAN_TO_WATCH`; any mark → `WATCHING`; no aired unwatched episodes →
  `COMPLETED`; manual pause/resume; a new episode airing on a completed show puts it back to
  `WATCHING` with that episode as next.
- "Mark season watched" = mark every aired episode of the season still unwatched, then recompute.
- "Mark all before this episode" = mark every aired earlier episode, then recompute. Confirm with a
  "You're skipping N episodes" dialog when that would skip any.
- Unmark = delete the watched row + newest event, then recompute; a completed show becomes
  `WATCHING` again.
- Movies: `watched_movie` row; no pointer.
- Unit tests: linear watch, gaps, marking ahead, season mark, mark-all-before dialog count,
  unmark/completed reversal, specials excluded, future episodes ignored, timezone-local "today".

## TMDB integration

- Accept **both** key styles: 32-char v3 key → `?api_key=…`; anything starting `eyJ` (v4 JWT) →
  `Authorization: Bearer …`. The dev key in use is v3.
- `/configuration` on save/start validates the key and supplies `images.secure_base_url` + sizes.
  Cache the image base in DataStore; never hardcode `image.tmdb.org`.
- Endpoints:
  - `/search/multi`, `/search/tv`, `/search/movie`
  - `/trending/all/week`, `/trending/tv/day`
  - `/discover/tv`, `/discover/movie` (popular / top rated / upcoming / on the air)
  - `/tv/{id}`, `/movie/{id}` with `append_to_response=credits,images,external_ids,watch/providers`
    and `include_image_language=en,null`
  - `/tv/{id}/season/{n}`
  - `/genre/tv/list`, `/genre/movie/list`
  - `/tv/{id}/recommendations`, `/movie/{id}/recommendations` (later row)
- Region: Settings `watchRegion`, default `Locale.getDefault().country` if supported, else `US`.
  Language: `en-US` default, stored; changing it re-fetches tracked metadata.
- Rate limiting: 4 concurrent, ~250 ms spacing, exponential backoff on 429/5xx, honour `Retry-After`.
- Caching (TMDB terms cap cached data at **6 months**):
  - Search/trending/discover: memory only, 15 minutes.
  - Opened but untracked title: 7 days, then evictable.
  - Tracked title: revalidate detail every 30 days; refresh seasons every 24 h only while the show
    is returning and the last known episode has aired; ended shows never.
  - No TMDB-derived row older than 180 days is displayed without a refresh attempt.
  - User data is never purged.
- Key storage: Keystore-encrypted value (AES/GCM) in DataStore; excluded from any future backup.
  Never logged; never put request URLs in logs (v3 keys travel in the URL).
- Dev convenience: `local.properties` (git-ignored) may hold `tmdb.devKey=…`; the **debug** build
  reads it into `BuildConfig.TMDB_DEV_KEY` and prefills Settings when no stored key exists. Release
  builds must not define the field. Source of the current dev key:
  `D:\Projects\TV-TIME-SelfHosted\claude\cache\tmdb-key.txt` (do not copy the value into source,
  docs, tests, screenshots or commits).
- Attribution: TMDB logo + "This product uses the TMDB API but is not endorsed or certified by TMDB."
  in About and Settings → TMDB. Also in `README.md`.

## Screens

### Home (single page)

```
[MiruDex mark]   [ 🔍  Search shows and movies… ]   [lists] [gear]
```

- Search pill centred, takes the remaining width. The bookmarks icon opens the Lists screen; the
  gear opens Settings.
- Tapping the search pill expands a full-screen search surface (same pill at top, keyboard focused),
  not a new activity.
- `LazyColumn` of rails with `contentType` per rail:
  1. Hero: most recent in-progress title — full-bleed backdrop, gradient scrim, title logo (fallback
     to text), `S3 E4 · Episode title`, progress bar, primary check button.
  2. **Continue Watching** — 16:9 landscape cards, progress, episode chip, "mark next" button.
  3. **Up Next** — aired next episodes, sorted by air date, day chip.
  4. **My Watchlist** — 2:3 posters, horizontal.
  5. **My Lists** — custom-list covers (2×2 poster collage or tinted fallback), only when lists exist.
  6. **Airing This Week** — if data exists.
  7. **Trending Now** / **New & Popular** — network rows; skeleton while loading, hidden offline.
  8. **Recently Watched** — from `watch_event`.
- Empty states: no key → "Add your TMDB key" card → Settings; no titles → "Find something to watch"
  with trending; offline with cache → local rails only, small offline chip.
- Watchlist sort/filter sheet: recently watched, date added, alphabetical; All/TV/Movies; status.
- Rails 2–9 are ordered by `HomePreferences` and can be hidden; a section title with a chevron folds
  the rail and the folded state is saved. The hero and the empty-library prompt stay fixed.

### Search surface

Recent searches (local, capped 10), trending, genre chips when empty. 300 ms debounce,
`collectLatest` cancels in-flight calls, 2-column poster grid, load-more, clear button, no-results
and offline states. Results show poster, title, year, TV/Movie badge, tracked checkmark, and a
quick "＋" to add without opening detail.

### Detail

Pushed screen. Full-bleed backdrop + gradient, back button, title logo or text, metadata row
(year · seasons/runtime · rating), primary action ("Mark S1 E1 watched" / "Mark watched"), watchlist
toggle, overflow (mark season, mark all before, remove, refresh metadata). Overview, genre pills,
cast, where-to-watch (streaming providers only; no rent/buy rows and no labels). Seasons dropdown +
episode list: still, number, title, runtime, air date, watched check. Long-press an episode → mark
through here. Movies: runtime, release date, director, cast.

### Settings

Pushed, grouped cards:

1. **TMDB** — key (masked, show/hide, Test), get-a-key link, language, region, attribution.
2. **Appearance** — accent swatches + hue slider, applied immediately, with a live preview card.
3. **Home** — Home layout: reorder the rails with arrows, switch each one on or off, reset to default.
4. **Backup & Restore** — Export backup, Import backup (MiruDex or Watchloom, preview first),
   Backup folder (SAF tree, e.g. a Google Drive folder), Restore latest, Automatic backup
   (daily, keeps 10), Back up now, Last backup.
5. **Notifications** — card present, disabled: "New episode reminders".
6. **Data** — cache size, clear image cache, clear cached metadata, clear all data (destructive
   confirm).
7. **Stats** — push a Stats screen.
8. **About** — version, MIT licence, open-source licences. TMDB attribution lives on the Licences
   screen only.

### Stats

Episodes watched, movies watched, total hours, shows tracking, episodes this week, 7-day bar chart
from `watch_event`. One screen, Canvas bars, no chart library.

### Lists (built in batch 6)

Reached from the bookmarks icon in the Home top bar and the Home **My Lists** rail. The Lists screen
is a 2-column grid of cover cards (2×2 poster collage, or a tinted icon when a list has no cached
posters), each with a three-dot menu for Rename, Colour and Delete; a `＋` in the header creates one.
Press and hold a card to pick it up — it lifts, scales and follows the finger — and drag it over
another card to swap places; releasing saves the order. That is the same order Home's **My Lists**
rail shows. List detail is a 3-column poster grid with the same pick-up-and-drop gesture and a
per-title menu (**Remove from list**); the order is saved on release. A title's detail page has an
**Add to list** button (labelled **In N lists** once a member) opening a bottom sheet of instant
toggles plus an inline "New list". Names are unique per phone, case-insensitively; blank or duplicate
names are rejected.
List colours are independent of the app accent. Lists and their items are user data: they survive
"clear cached details", are included in backups, and are only removed by "clear all data" or by
deleting the list. Watchloom list-only entries get a minimal placeholder title so the screen has a
name until the TMDB refresh fills it in. An import numbers each list's items in file order, so a CSV
list reads top to bottom exactly as the sheet does.

## Backup & Restore (built in batch 5)

- `BackupEnvelope` JSON: `format: "mirudex-backup"`, `formatVersion: 1`, `appVersion`,
  `exportedAt`, `settings` (no TMDB key, no folder URI), `titles`, `seasons`, `episodes`,
  `tracked`, `watchedEpisodes`, `watchedMovies`, `watchEvents`, `lists`.
- Manual file `mirudex-backup-YYYYMMDD.json` via `CreateDocument`/`OpenDocument`.
- Auto file `mirudex-auto-YYYYMMDD-HHmm.json` into a persisted SAF tree URI (a Google Drive folder
  appears in the system picker). WorkManager periodic job, network constraint, keep N (default 10),
  prune only our prefix.
- Restore: "Restore latest" opens the newest `mirudex-*.json` in the chosen folder (sorted by the
  timestamp in the file name; provider `lastModified` is unreliable on Drive). Import uses the
  system picker for any JSON. Both show a preview (titles, episodes, films, lists, date, version)
  with Merge (default) or Replace.
- Watchloom import: the export always carries ids, so map by exact `(mediaType, tmdbId)` only; keep
  statuses + watched state + lists in Merge, and never overwrite an existing status. Replace clears
  the library first. Imported titles with no cached metadata are refreshed from TMDB afterwards
  (detail + seasons) so Home has posters and progress.
- Never include the TMDB key or SAF permission URIs.

## Open source (GitHub, MIT)

- `LICENSE` — MIT, "Copyright (c) 2026 Christopher Albuquerque".
- `README.md` — what it is, screenshots, features, "bring your own TMDB key", build steps
  (`gradlew assembleDebug`), privacy note, TMDB attribution/disclaimer, licence.
- `.github/workflows/android.yml` — `./gradlew test :app:assembleDebug` on push/PR. No secrets in
  the workflow; the TMDB key is entered at runtime, never in CI.
- `.gitignore` — `local.properties`, `keystore/`, `build/`, `.gradle/`, `.shot*/`, `.idea/`,
  `*.iml`, `captures/`.
- Dependencies must stay MIT/Apache-2.0 compatible (AndroidX, Compose, OkHttp, Coil, kotlinx).
- Commits use the repository's configured author identity and the project's own voice; keep
  messages, PRs, issues and releases first-person and free of tooling footers.
- Optional later: `gitleaks` CI step to catch a pasted key.

## Offline and performance

- Startup paints from Room; no network on the cold-start path.
- Only search/trending need the network; everything else reads Room.
- One `@Transaction` query for Home rails; `LIMIT` on every rail; no full-table scans.
- `@Immutable` models, stable keys, `contentType`, no lambdas allocated in rows; gradients via
  `drawWithCache`; Coil requests sized to the card (e.g. `size(240, 360)`), never full-res.
- `profileinstaller` for baseline profiles; later a macrobenchmark module. Verify with
  `adb shell dumpsys gfxinfo app.mirudex` before calling it done.
- No backdrop blur, no large `RenderEffect` areas, no per-frame allocations in the hero.

## Build / run / test

```
tools/build.ps1     # JDK 17 + GRADLE_USER_HOME + jar-lock retry
tools/connect.ps1   # wireless ADB, port via mDNS
tools/install.ps1   # install -r --user 0, launch, optional screenshot
```

- Build: `.\tools\build.ps1 test :app:assembleDebug`
- Install + screenshot: `.\tools\install.ps1 -Shot .shots\batchN.png`
- Phone: Galaxy S21 Ultra, wireless ADB. Emulator `Braindance` (Pixel 6, API 36) for quick checks.
- Everything on D:. No new caches on C:.
- Tests: `:core:model` (next-episode rules, image URLs), `:core:tmdb` (MockWebServer fixtures),
  `:core:data` (converter round trips; in-memory Room for keys/cascade/stats still to add).
- Never call TMDB from tests. Fixtures only.

## Batches

Every batch: builds, unit tests pass, APK installed, screenshot taken, commit made.

### Batch 0 — Scaffold + theme engine + shell
1. `D:\Projects\MiruDex` git repo, multi-module Gradle project, version catalog, `.gitignore`,
   `LICENSE` (MIT), `README.md` stub, `plan.md` (this file).
2. `MiruDexApp`, `AppContainer`, `MainViewModel`, `MiruDexRoot` with the screen stack and
   `AnimatedContent`.
3. Theme engine: `MiruThemePrefs`, `miruColors`, `MiruTheme`, `LocalMiruColors`, accent presets,
   DataStore persistence, edge-to-edge + transparent bars.
4. Home shell: top bar (mark, centred search pill, gear), black page, empty-state card; Settings
   shell with grouped cards, the disabled Backup & Restore + Notifications cards, and Appearance
   swatches that recolour immediately.
5. `tools/build.ps1`, `connect.ps1`, `install.ps1` written fresh.
6. GitHub Actions workflow.

**Acceptance:** APK installs; tapping an accent recolours the running app with no flicker or restart;
gear opens Settings; Back returns Home.

### Batch 1 — TMDB client + key + search
1. OkHttp client, DTOs, mappers, `TmdbApi` with v3/v4 auth, `/configuration` image base, throttling,
   typed errors (`NoKey`, `InvalidKey`, `Offline`, `RateLimited`, `Server`).
2. Keystore-encrypted key store; `local.properties` debug prefill only; Settings TMDB section with
   Test + language + region + attribution.
3. Search surface: debounce, paging, Coil posters, recent searches, trending, skeleton/empty/
   offline/error states.
4. Detail navigation from a result (metadata only, no tracking yet).

**Acceptance:** with the dev key, search returns real titles and posters; bad key shows a clear
error; airplane mode shows the offline state; key survives restart.

**Shipped (2026-12-02):** `TmdbClient` (v3 query key + v4 bearer, 4-way concurrency gate, retry/
backoff, typed errors), `SecureKeyStore` (Keystore AES/GCM), `TmdbPreferences` (language, region,
image base, recent searches), `TmdbRepository`; Settings TMDB section (masked key dialog with Test &
save, clear, language/region pickers, attribution); search with 300 ms debounce, paging, recent
searches and trending; metadata detail screen; debug dev-key prefill from `local.properties`.
`:core:tmdb` + `:core:model` unit tests (18) cover auth, mapping, 401/429/offline and image URLs.
Verified on `fluxtest`: home, search empty/results/trending, detail, settings, instant accent
change, key dialog. Region is stored now and will drive availability in a later batch.

### Batch 2 — Room + tracking + detail
1. Schema v1 (v2 adds `title.availability`), DAOs, `exportSchema`, hand-written migrations.
2. Repositories: catalog upsert, tracked upsert, mark/unmark transaction, stats queries.
3. `:core:model` next-episode rules with the full unit-test suite.
4. Add/remove watchlist from search and detail; detail screen with seasons/episodes, cast,
   where-to-watch, mark buttons, mark-through-here, season mark.
5. Cache policy (TTL, eviction, 6-month rule); add flow fetches all seasons with progress.

**Acceptance:** add a show → all seasons cached; mark E1 → next is E2; kill and reopen offline →
same state; pointer tests pass; no rewatch UI anywhere.

**Shipped (2026-12-04):** nine tables and schema v2 (`title.availability` added with a hand-written
`1→2` migration so a cached title keeps its where-to-watch row offline); `CatalogDao`/`TrackingDao`/
`ListDao`; `CatalogRepository`, `TrackingRepository` (transactional mark / unmark / mark-season /
mark-through / movie, `TrackedState`, `LibraryStats`), `Library` (DB + 180-day eviction) and
`LibraryRepository` (TMDB↔cache join with offline fallback, add with per-season progress, lazy
season load). Detail is fully wired: watchlist button, status menu, progress bar, next episode,
expandable seasons with per-episode checks, "mark all before this", where-to-watch chips and cast.
Search results carry a one-tap watchlist toggle with snackbar feedback. The back stack is
`rememberSaveable`, so the process being killed returns to the same title and renders it from Room.
`NextEpisodeEngine` has 18 tests; converters have 9 round-trip tests (51 total across the three
modules). Verified on `fluxtest`: add → 9+10 episodes cached; mark E4 → next E5; mark season → 47%
and next S2 E1; status → Paused instantly; film add → mark watched → Completed; airplane mode →
process death → reopen → same 21%, seasons, providers; no rewatch UI anywhere.
Batch 3 supplies the Home rail that makes the offline library reachable without search.

### Batch 3 — Home rails
1. Hero + Continue Watching, Up Next, My Watchlist, Airing This Week, Recently Watched.
2. Trending/New & Popular rows with skeletons and offline hiding; "See all" sheets.
3. Check button on cards, undo snackbar, progress bars, new-episode badge, sort/filter sheet.
4. Netflix-style design pass: typography, spacing, gradients, poster ratios, dark palette.

**Acceptance:** mark from Home → rail reorders instantly and survives restart; 120 Hz with no jank
(`dumpsys gfxinfo`); offline still shows local rails.

**Shipped (2026-12-05):** `Home.kt` models (`HomeCard`, `RecentWatch`, `HomeFeed`, air-date and
new-episode helpers); `HomeDao` joined projections (`observeCards`, `observeRecentWatches`);
`HomeRepository.buildHomeFeed` owns every rail rule (continue/up-next/watchlist/airing/recent,
sorting, 7-day window, progress clamp) and `HomeFeedTest` covers it with 8 tests (76 total, all
green). `HomeViewModel` streams Room, loads the two TMDB trending windows only when a key exists,
hides them when offline, and runs one-tap marks with a pending spinner and snackbar undo.
`HomeScreen` is the full Netflix-style page: hero with progress and a mark button, continue-watching
wide cards, poster rails with per-card check buttons, new-episode badges, see-all grids in a
`ModalBottomSheet`, watchlist sort sheet (recent / title / release, saveable), live stats and the
privacy footer. Verified on `fluxtest`: rails from the test library, mark → snackbar → undo,
sort reorders instantly, see-all grid, detail from a discovery poster, process death restores the
detail screen, airplane mode hides both discovery rails and keeps every local rail. Warm scroll on
the 60 Hz emulator debug build: 13% janky frames, 25 ms median (real-device 120 Hz check moves to
the baseline-profile batch).

### Batch 4 — Settings, stats, polish
1. Data/storage card, clear cache actions, clear all data confirm.
2. Stats screen with the 7-day bar chart.
3. About with MIT licence, TMDB attribution + logo, dependency licences.
4. Empty/error states everywhere; accessibility (content descriptions, font scale 200%).
5. Debug menu (fake library, jump to screen) for screenshots.

**Acceptance:** fresh install → add key → add a show → watch → stats update; every screen has an
empty/offline/error state.

**Shipped (2026-12-05):** stats and maintenance live in the data layer, not the UI: `Stats.kt`
(`DayActivity`, `LibrarySnapshot`, `buildWeek`) buckets watch events into a rolling seven-day window
in the device zone, and `StatsRepository` combines event times with tracked/watched counts. Clearing
is a single Room transaction in `MaintenanceRepository` — "clear cached details" drops untracked
titles, seasons and episodes and keeps the library, "clear all data" empties every table but leaves
the TMDB key and appearance. The app module adds `StorageRepository`, which measures the DB files and
Coil's disk cache, clears both caches, and wipes recent searches with "clear all data". `StatsScreen`
is a gradient week hero, a seven-day bar chart (peak-scaled, today accented, zero days as stubs), an
all-time grid and a first-run card; labels are two letters so 200% font scale stays on one line.
`SettingsScreen` gains a "Your data" card (footprint, library, artwork size, clear actions behind
`AlertDialog`s with snackbar feedback) and a Licences screen with the full MIT text, TMDB attribution
and the Apache-2.0 dependency list. A debug-only "Developer" section loads a synthetic
`DemoLibrary` (no network) and jumps to Stats. 82 tests, all green; verified on `fluxtest` (chart,
clear cache, clear all → empty home + empty stats, licences, demo load, 200% font scale) and on the
phone (existing library: 41 this week, 40 episodes, 1 film; 3.4 MB data + 2.5 MB artwork).

### Batch 5 — Backup & Restore, Drive folder, Watchloom import
1. Versioned `mirudex-backup` JSON with every table, settings minus the TMDB key and SAF URIs.
2. Export to a file, import from a file, Merge or Replace behind a preview.
3. Backup folder (persisted SAF tree, works with the Drive folder in the picker), "Restore latest",
   daily WorkManager backup that keeps the last 10 files.
4. Watchloom export import (tracking, watched episodes/movies, custom lists), then a best-effort
   TMDB refresh so imported titles have posters and episodes.

**Shipped (2026-12-06):** `BackupCodec` owns the format (a `format` marker rejects foreign JSON
before parsing; Watchloom ids are always present, so mapping is exact `(mediaType, tmdbId)` with
no title fallback). `BackupRepository` reads and writes whole tables in one transaction; Merge lets
the file win on shared MiruDex rows but never overwrites an existing Watchloom status, Replace
clears the library first. `BackupFiles` caps reads at 64 MB, keeps the persisted tree permission,
and sorts "latest" by the timestamp inside our file names because provider `lastModified` is
unreliable on Drive. `AutoBackupWorker` runs daily with a network constraint and prunes only
`mirudex-auto-*`. Restored/imported titles without metadata are refreshed from TMDB in the
background (detail + seasons, recomputing the next pointer from the watched set). 75 tests, all
green (10 backup codec tests); verified on `fluxtest`: export → import preview → Merge, folder
pick + auto backup (`mirudex-auto-20261205-2333.json`), Watchloom Replace and Merge (paused status
preserved, no duplicate episodes/lists), clear all data → Restore latest restored 4 titles + 5
episodes.

### Batch 6 — Custom Lists
1. List models and pure ordering/preview rules in `:core:model`.
2. `ListDao` joins and `ListRepository` (create, rename, recolour, delete, membership, reorder,
   create-and-add) exposed through `Library`.
3. Lists screen (grid, create/rename/colour/delete dialogs), list detail (poster grid, move/remove),
   and an "Add to list" sheet on detail with inline create.
4. Home bookmarks icon and **My Lists** rail; navigation entries for Lists / ListDetail.
5. Keep list titles through cache clears; include lists in backup; Watchloom list-only placeholders.

**Shipped (2026-12-06):** `Lists.kt` (`ListEntry`, `CustomList`, `CustomListDetail`, `ListRules`
preview/move helpers, 5 tests). `ListDao` gained list CRUD, case-insensitive unique-name lookups,
ordering and `ListItemRow` joins; `ListRepository` wraps them with an injected clock and
`toggle`/`move` (rewrites `sortIndex` 0..n−1). `MaintenanceDao` keeps titles referenced by a
`list_item` when clearing cached details, and `clearAll` now empties lists and list items. Backup
already carried `lists`; Watchloom import maps by name, creates placeholder titles for list-only
entries, and restore recreates lists and their items. UI: `ListsScreen`, `ListDetailScreen`,
`AddToListSheet`, shared dialogs, `ListCover` collage and `ListPalette`; detail's **Add to list**
button and Home's bookmarks icon + **My Lists** rail; the `rememberSaveable` screen stack learned
`lists` and `list:<id>`. 80 tests, all green. Verified on `fluxtest`: create, add from detail
(toggle and inline create-and-add), rail, reorder, recolour, remove, delete, empty states, and the
list surviving a force-stop.

### Batch 7 — CSV export/import
1. A flat RFC 4180 CSV, one row per title, readable in any spreadsheet.
2. Export every tracked title, its status, dates, next episode, watched episodes and list names.
3. Import that CSV back (same format), reusing the Watchloom importer with Merge or Replace.
4. Keep the JSON backup as the authoritative restore point; the CSV is a portable copy.

**Shipped (2026-12-06):** `CsvFormat.kt` holds `CsvRow`, `CsvParse` and `CsvCodec` (header,
RFC 4180 reader/writer, `;`-delimited episode and list cells with escaping). `BackupRepository`
gained `exportCsv`, `parseCsv`, `previewCsv` and `importCsv`; the shared import path was renamed
`importLibrary` and now carries `year`, `addedAt` and `lastWatchedAt` from the file. Settings has an
**Export CSV** row and the import picker accepts JSON, CSV and plain text; the preview names the
source. 87 tests, all green (7 CSV codec tests); verified on `fluxtest`: export to Download (762 B,
4 titles, 5 episodes, Weekend list) → import preview ("Import this CSV?", 4 titles · 5 episodes ·
1 list) → Merge reported "Restored 4 titles." TV Time GDPR import was dropped at the user's request.

### Batch 8 — Home layout, list reorder, quieter copy
1. Settings gets a Home layout screen: reorder the Home sections with arrows and switch each off.
2. Tapping a section title on Home folds that rail; order, visibility and folds are remembered.
3. Detail's "Where to watch" lists streaming providers only — no Rent, no Buy, no "Stream" label.
4. Lists reorder by long-press (the dialog in this batch; replaced by direct drag in batch 9), and
   Home's My Lists rail follows the same order.
5. Strip the privacy/attribution footers from Home, Lists, Detail, Stats and Settings; TMDB
   attribution stays on the Licences screen.

**Shipped (2026-12-07):** `HomeSection` and `HomeLayout` in `:core:model` define the order, the
hidden set and the folded set, dropping unknown or duplicate ids and appending new sections.
`HomePreferences` stores all three in DataStore. Home renders the saved order, gives each titled rail
a chevron that folds it, and Settings gained **Home → Home layout** with arrows, switches and
**Reset to default**. `ListDao.listsOrdered` + `setListSort` and `ListRepository.moveList` back the
**Reorder lists** dialog, opened by long-press or the overflow. The JSON backup carries the layout in
`BackupSettings`, and blank fields in older backups leave it untouched. Removed: rail subtitles
("Collections you made", "N waiting"), the Home and Lists privacy footers, "Metadata provided by
TMDB", the JustWatch line, the Stats footer, "Watched on this phone", and the account/cloud wording
in Settings. 93 tests, all green. Verified on `fluxtest`: reorder and hide on Home, fold a rail, list
reorder showing on both Lists and Home, a streaming-only Where to watch on *Dune: Part Two*, and the
layout surviving a force-stop.

### Batch 9 — Drag to reorder, canon MCU list
1. Replace the **Reorder lists** dialog with a direct gesture: press and hold a list card, drag it
   over another, release to drop. The card lifts, the others shift, and the order saves on release.
2. Do the same inside a list: press and hold a poster to pick it up and drag it anywhere in the
   grid; **Move up** / **Move down** leave the per-title menu.
3. Make CSV/Watchloom imports number list items in file order so an imported list keeps its order.
4. Ship a **MCU Canon (release order)** list: every canon film and Marvel Studios series released by
   December 2026, plus the Netflix Defenders saga, ordered by the release date of the first film or
   season.

**Shipped (2026-12-07):** `GridReorder` in `:app/ui/components` is one `LazyVerticalGrid` gesture
for both grids: `detectDragGesturesAfterLongPress`, a lifted card with a 1.05× scale and 18 dp
shadow, live index swaps as the finger crosses a slot, and a 180 ms settle on drop. It hands the
final key order back through `ListRules.applyOrder`, which drops unknown keys, collapses repeats and
keeps titles the drag never saw. `ListRepository.reorderLists` / `reorderItems` renumber `sortIndex`
in one transaction, so Home's My Lists rail and the Lists page still share the order. List detail now
keys grid items as `"movie:1726"` because a `MediaKey` cannot live in the saved-state `Bundle`.
`ImportedList.toBackupList` numbers items from the file, fixing the old all-zero `sortIndex` that
made imported lists rely on insertion order. The MCU list was generated from TMDB ids (64 titles,
released through *VisionQuest*, October 2026; *Avengers: Doomsday* is December 18 and not out yet)
and imported through the CSV path. 94 tests, all green. Verified on `fluxtest`: a list dragged onto
another list's slot and the new order read back from Room, an item dragged within the MCU list and
persisted, then dragged back to release order; Home's rail followed. The phone has the APK and
`/sdcard/Download/mcu-canon.csv` ready; the import needs an unlocked screen.

### Batch 10 - Bottom-sheet detail, status button, Pick it back up
1. Detail opens as a rounded, scrollable bottom sheet over the current screen instead of a new
   page; dragging down at the top or pressing Back dismisses it.
2. The old watchlist dropdown becomes the status button itself: tap adds/removes the title, hold
   opens a rounded status sheet (five statuses plus Remove). Statuses have fixed icons and colours
   that ignore the app accent: Add to Watchlist (plus, grey), Plan to watch (clipboard, blue),
   Watching (TV, yellow), Paused (pause, orange), Stopped (X, red), Completed (check, green).
3. New titles default to Plan to watch. A mark overrides a manual status and moves the title to
   Watching (or Completed for a film); metadata refreshes leave a manual status alone.
4. List membership is drawn as wrapping chips with colour dots; a separate bookmark-and-pencil box
   on the right opens the existing add/remove-from-lists sheet.
5. Detail sections run Overview, Seasons, genre tags, Cast, Where to watch. Overview clamps to two
   lines with Show more / Show less.
6. Home gains a configurable **Pick it back up** section right after Continue Watching, shown only
   when a show is paused. Continue Watching now includes any show with watched episodes, excludes
   Paused/Stopped/Completed, and sorts by newest watched mark.
7. CSV/JSON imports understand `stopped`/`dropped` as Stopped.

**Shipped (2026-12-22):** `WatchStatus.STOPPED` added (stored by enum name, no Room migration);
`TrackingRules` split into `statusAfterProgress` for marks/unmarks and `statusAfterRefresh` for
metadata refresh. `MiruColors.statusColor` holds the fixed six-colour palette. `DetailScreen` is a
`ModalBottomSheet` (close button, pull-down at top, contained list) with the hold-to-pick
`StatusButton`, `StatusSheet`, wrapping list chips and the pencil box feeding `AddToListSheet`.
Home's rail builder adds `pickItBackUp`, filters Paused/Stopped out of Continue Watching, and
anchors the new `PICK_IT_BACK_UP` section behind Continue Watching in saved layouts. 97 tests, all
green. Verified on `Braindance`: sheet open/scroll/pull-down dismiss over Home, Iron Man's clamped
overview and Show more/less, list chips and add-to-list sheet, long-press status picker with all
five fixed colours, tapping adds as Plan to watch and removing, and The Quiet Coast paused so it
leaves Continue Watching and appears under Pick it back up. Debug APK installed with `-r` on the
phone (data preserved).

### Batch 11 - Public repo and in-app updates
1. Publish the repository publicly under MIT, with a README that describes the finished app and
   how to build it.
2. Every push to `main` builds, tests, signs and publishes a GitHub release tagged
   `build-<commit count>`; `versionCode` is that same count.
3. Add **Settings -> Updates**: check now, automatic checks while the app is open (every launch,
   daily or weekly), and optional automatic install. A prompt appears when an automatic check finds
   a newer build.
4. Download the release APK from GitHub, verify its SHA-256 digest and signing certificate, then
   install it with the PackageInstaller session API. No token is needed because the repo is public.
5. Keep the debug and release packages separate, and keep the signing key out of the repo.

**Shipped (2026-12-22):** `GitHubReleases` reads `releases/latest` anonymously, parses
`build-<code>` and the APK asset, downloads it with progress and checks GitHub's `sha256:` digest.
`Updater` + `UpdateSettings` store auto-check, frequency, auto-install and the last check in
DataStore; `ApkInstaller` verifies the package name, a higher version code and the same signing
certificate before committing a PackageInstaller session. `UpdatesCard` and `UpdatePromptDialog`
add the Settings section and the foreground prompt; `MainActivity.onStart` starts an automatic
check. `.github/workflows/release.yml` signs with repo secrets and publishes the APK; the old
`android.yml` now runs on pull requests only. 105 tests, all green. `versionCode` is the commit
count, `versionName` starts at 1.0.0. The first release, `build-12`, was published with its APK and
GitHub's SHA-256 digest; on the emulator the installed build 12 reports "Up to date - 1.0.0 (12)".

### Dropped
- Rewatch, local airing reminders and the calendar view were dropped at the user's request.
- TV Time GDPR import was dropped; CSV is the portable interchange format.


## Secrets

- The developer TMDB key lives only in `local.properties` (git-ignored) for the debug build, and at
  runtime in the app's encrypted prefs. It must never appear in source, tests, fixtures, docs,
  commits, screenshots or logs. Release builds compile with an empty key; users bring their own.
- The release signing key lives in `keystore/` (git-ignored) locally and in the
  `KEYSTORE_BASE64` / `KEYSTORE_PROPERTIES` GitHub Actions secrets. It is never committed.
- Public repo: assume every push is public. Re-read the diff before pushing.
- No analytics, no crash reporting, no request-URL logging (v3 keys are in the URL).

## Risks

- "Clear app data" still wipes the library, but Backup & Restore (batch 5) covers recovery; the
  daily job needs a folder picked in Settings first.
- TMDB terms: non-commercial, attribution, no cache older than 6 months, ~40 req/s. Build the
  refresh policy in from batch 2.
- Google Drive via SAF depends on the Drive app being installed; test on the phone, not the emulator.
- `(mediaType, tmdbId)` everywhere — the single most important schema rule.
- Theme switching must stay pure Compose; one `recreate()` breaks the "instant" requirement.
- MIT means no copying TabiKado code; the patterns are reusable, the files are not.
