<p align="center">
  <img src="docs/screenshots/discover.png" alt="Reelist Discover catalog (Light)" width="260" />
  <img src="docs/screenshots/detail.png" alt="Reelist movie details and ratings" width="260" />
  <img src="docs/screenshots/watchlist.png" alt="Reelist Favorites library (Dark)" width="260" />
</p>

# Reelist - Movie & Series Search App

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**Reelist** is a native Android application written in Kotlin for discovering movies and TV series, filtering results by media type and release year, inspecting full metadata, and saving offline-ready favorites. It integrates with the HTTPS OMDb API and ships with a built-in offline Demo Mode so the app works immediately out of the box without requiring an API key on first launch.

Originally created for the **Mobile Programming** course at **Ma Chung University**, and modernized in v2.0.0 with Kotlin, Coroutines, ViewModel + StateFlow, Room with KSP, Glide, edge-to-edge Android 15 support, and an Apple HIG-inspired Liquid Glass / Glassmorphism interface.

---

## Features

- **Cross-Version Real-Time Liquid Glass UI (Android 10+)**: Inspired by Apple Human Interface Guidelines (Materials and Liquid Glass), featuring a soft ambient aurora canvas, specular top-lit frosted glass chrome (toolbar pills, search capsule, cards, and chips), a floating translucent bottom dock over scrolling posters, GPU `RenderEffect` / `FLAG_BLUR_BEHIND` backdrop blur on Android 12+ (`API 31+`), and a pure-Kotlin real-time StackBlur backdrop path on Android 10 and 11 (keeping `minSdk 24`).
- **Real-Time OMDb Search & Pagination**: Search movies and TV series via the HTTPS OMDb REST API with paginated loading and typed error handling.
- **Quick-Discovery & Recent Search Chips**: One-tap frosted discovery pills and Room-backed recent search chips right beneath the search bar for instant exploration and history cleanup.
- **Rich Ratings, Awards & Quick Actions**: Detail bottom sheets display IMDb, Rotten Tomatoes, and Metacritic score pills alongside Awards and Box Office metadata, plus one-tap **Watch Trailer** (YouTube) and **IMDb** links.
- **Watchlist, Watched Tracking & Personal Ratings**: Track titles across **All**, **Watchlist**, and **Watched** views, rate watched entries with 1 to 5 personal stars, sort your library by Recent, Rating, Year, or Title, and swipe to remove favorites with instant **Snackbar Undo**.
- **Built-in Offline Demo Mode**: Launches directly into a curated 12-title offline catalog (movies and TV series with complete plots, cast, directors, IMDb/Rotten Tomatoes/Metacritic scores, awards, and box office data) when no OMDb API key is configured.
- **In-App & Build-Time API Key Setup**: Paste a personal OMDb key inside the app's API Key bottom sheet or inject `OMDB_API_KEY` via `local.properties` or an environment variable.
- **Advanced Filtering**: Filter both search results and trending titles by media type (All, Movies, Series) and release year.
- **Offline-Ready Favorites & Non-Destructive Room Migrations**: Bookmark titles into Room SQLite with automatic metadata caching and non-destructive schema migration (`v2 -> v3`) that preserves saved favorites across upgrades.
- **Flicker-Free Dark & Light Themes**: Persisted Light and Dark Liquid Glass themes applied in `ReelistApplication` before the first activity renders, preserving search state and active tab across theme toggles and configuration changes.
- **Share Sheet Support**: Share formatted movie and series summaries directly with other apps.

---

## Tech Stack

- **Language**: Kotlin 2.1 (JDK 17)
- **Android SDK**: `compileSdk 35`, `targetSdk 35`, `minSdk 24`
- **Architecture**: MVVM (`AndroidViewModel`, `StateFlow`, `SharedFlow`, `MovieRepository`)
- **Concurrency**: Kotlin Coroutines (`viewModelScope`, `Dispatchers.IO`)
- **Local Storage**: Room Persistence Library (Schema v3 with KSP export and `MIGRATION_2_3`) + `SharedPreferences`
- **Image Loading**: Glide 4.16 with disk caching and color-coded initials fallback
- **UI**: XML ViewBinding, Material Components, Apple HIG-inspired Liquid Glass surfaces (specular layered drawables, floating frosted dock, Android 12+ `RenderEffect` / `FLAG_BLUR_BEHIND` blur + Android 10-11 pure-Kotlin StackBlur), `RecyclerView` (`ListAdapter` + `DiffUtil` + `ItemTouchHelper` swipe-to-undo), `BottomSheetDialogFragment`, and `WindowInsetsCompat` edge-to-edge handling
- **Networking & Parsing**: HTTPS-only `HttpURLConnection` with strict timeouts and `org.json`

---

## Getting Started

### Prerequisites

- Android Studio Ladybug / Meerkat or newer
- JDK 17
- Android SDK Platform 35

### Optional: Configure an OMDb API Key

Reelist runs in **Demo Mode** by default with zero setup. To enable live OMDb search, use either option:

1. **In-App Setup (Recommended)**: Open the app, tap the key icon in the top bar (or the Demo Mode banner), and paste a free key from [omdbapi.com](https://www.omdbapi.com/apikey.aspx).
2. **Build-Time Setup**: Add your key to `local.properties` (ignored by Git) or set an `OMDB_API_KEY` environment variable:
   ```properties
   OMDB_API_KEY=your_key_here
   ```

### Build & Test Commands

```bash
# Run JVM unit tests
./gradlew testDebugUnitTest

# Run Android Lint checks
./gradlew lintDebug

# Build debug APK
./gradlew assembleDebug

# Build R8-minified release APK
./gradlew assembleRelease
```

---

## Project Structure

- [app/src/main/java/io/github/bennypepper/reelist/](app/src/main/java/io/github/bennypepper/reelist/) - Kotlin source code (`ReelistApplication`, `data/local`, `data/remote`, `data/MovieRepository`, `ui`)
- [app/src/main/res/](app/src/main/res/) - XML layouts, vector drawables, day/night themes, and localized string resources
- [app/src/test/java/io/github/bennypepper/reelist/](app/src/test/java/io/github/bennypepper/reelist/) - JUnit 4 unit tests for OMDb parsing, URL encoding, model extensions, Demo Catalog metadata/filtering, and library filter/sort logic
- [gradle/libs.versions.toml](gradle/libs.versions.toml) - Centralized Gradle Version Catalog
- [.github/workflows/ci.yml](.github/workflows/ci.yml) - GitHub Actions workflow running unit tests, lint, and debug assembly

---

## License

This project is licensed under the MIT License. See [LICENSE](LICENSE) for details.
