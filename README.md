# MiruDex

A local-only TV and movie tracker for Android. Episode-level progress, a watchlist, custom lists,
search and detail pages - with no account, no cloud and no analytics. Your library lives in a local
database on the phone; TMDB is the only service used for metadata and artwork.

Built with Kotlin and Jetpack Compose, in the spirit of TabiKado's structure and performance: a
single activity, one screen stack, dark surfaces and no decorative blur.

## Features

- **Home** rails for Continue Watching, Pick it back up, Up Next, trending and your lists. Sections
  can be reordered, hidden and folded, and the layout survives restarts and backups.
- **Search** for films and shows on TMDB, with trending and discover rows.
- **Detail** as a rounded bottom sheet: overview, seasons and episodes, genres, cast and where to
  watch (streaming only).
- **Episode tracking**: mark an episode, a season or everything before it, with a next-episode
  rule that handles specials and air dates.
- **Statuses** with fixed colours: Plan to watch, Watching, Paused, Stopped and Completed. Tap the
  status button to add or remove a title; hold it to pick a status. New titles start as Plan to
  watch, a first mark moves them to Watching (or Completed for a film), and a completed show with
  a newly aired episode returns to Watching.
- **Custom lists** with colours, add-from-detail, and press-and-hold drag reordering for lists and
  the titles inside them.
- **Stats** for episodes, hours, shows, films and the last seven days.
- **Backup & Restore**: a versioned JSON backup, a portable CSV export, import from MiruDex,
  Watchloom or CSV, and daily automatic backups into a folder you choose.
- **In-app updates** from GitHub releases (see below).
- **Dark theme** with a runtime accent colour; changing it recolours the app instantly.

## Bring your own TMDB key

MiruDex has no shared key and no backend. Create a free [TMDB](https://www.themoviedb.org/) account,
request an API key, and paste it into **Settings -> TMDB**. The key is stored encrypted on the
device and is never included in an export.

## Updates

Release builds check the public GitHub repository for a newer build. Open **Settings -> Updates**
to check now, choose how often it checks automatically, or let it install without asking first.
The APK is downloaded from the latest GitHub release and verified against GitHub's SHA-256 digest
and the installed app's signing certificate before Android installs it. Android asks once for
permission to install unknown apps; after that, updates install in place.

Each push to `main` builds, tests, signs and publishes a release tagged `build-<commit count>`.
`versionCode` is that same commit count, so the app can tell which release is newer. Debug builds
use a separate package (`app.mirudex.debug`) and are not updated in place by the release updater.

## Building

Requirements: JDK 17 and Android SDK 36. Everything else comes from the Gradle wrapper.

```bash
./gradlew test :app:assembleDebug
```

The debug APK lands in `app/build/outputs/apk/debug/app-debug.apk`. On Windows, `tools\build.ps1`
wraps Gradle with the right JDK and Gradle home, and `tools\install.ps1` installs over wireless ADB.

For a signed release build, put `release.jks` and a `keystore.properties` file
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) in `keystore/`. That folder is
git-ignored. Without it, the release build falls back to the debug signing key, which is fine for
local testing but cannot update a GitHub release.

```bash
./gradlew test :app:assembleRelease
```

## Privacy

- No accounts, no Firebase, no analytics, no crash reporting.
- The library and watch history stay on the device and are never uploaded. They leave only when
  you export a backup yourself.
- Network requests go to TMDB for metadata and artwork, and to GitHub to check for and download an
  update. Nothing else is contacted.
- Android cloud backup and device transfer are disabled for the app.

## Attribution

This product uses the TMDB API but is not endorsed or certified by TMDB.

TMDB and the TMDB logo are trademarks of TMDB. Poster and backdrop artwork is served by TMDB and
remains the property of its respective owners.

## Licence

[MIT](LICENSE) (c) 2026 Christopher Albuquerque.
