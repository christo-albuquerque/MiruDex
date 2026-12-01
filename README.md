# MiruDex

A local-only TV and movie tracker for Android. Episode-level progress, a watchlist, search and
detail pages — with no account, no cloud and no analytics. Your library lives in a local database
on the phone; TMDB is the only service the app talks to, and only for metadata and artwork.

Built with Kotlin and Jetpack Compose, in the spirit of [TabiKado](https://github.com/christo-albuquerque/TabiKado)'s
structure and performance: a single activity, one screen stack, dark surfaces and no decorative
blur.

> **Status:** early development. The shell, theme and settings are in place; search, tracking and
> the library arrive in the next batches. See [`plan.md`](plan.md) for the full roadmap.

## Bring your own TMDB key

MiruDex has no shared key and no backend. You create a free [TMDB](https://www.themoviedb.org/)
account, request an API key, and paste it into Settings once that screen ships. The key is stored
encrypted on the device and is never included in an export.

## Building

Requirements: JDK 17, Android SDK 36. Everything else comes from the Gradle wrapper.

```bash
./gradlew test :app:assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/app-debug.apk`. On Windows, `tools\build.ps1` wraps
Gradle with the right JDK and Gradle home; `tools\install.ps1` installs over wireless ADB.

## Privacy

- No accounts, no Firebase, no analytics, no crash reporting.
- User data never leaves the device unless you export it yourself (a later batch).
- Network requests go to TMDB only, and only when you search, browse or refresh metadata.
- Android cloud backup and device transfer are disabled for the app.

## Attribution

This product uses the TMDB API but is not endorsed or certified by TMDB.

TMDB and the TMDB logo are trademarks of TMDB. Poster and backdrop artwork is served by TMDB and
remains the property of its respective owners.

## Licence

[MIT](LICENSE) © 2026 Christopher Albuquerque.
