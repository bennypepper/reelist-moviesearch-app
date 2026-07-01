# Reelist — Movie Search App

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**Reelist** is a premium native Android application written in Java that allows users to search for movies and TV series, view details, apply custom filters, and save favorites offline. This app retrieves real-time movie details by integration with the RESTful OMDb API.

Developed as a final project for the **Mobile Programming** course at **Ma Chung University**.

---

## Features
- **Real-Time Search**: Search movies and series from a database of millions via the OMDb REST API.
- **Advanced Filtering**: Filter results by content type (Movies, TV Series, or All) and release year.
- **Search Suggestions & History**: Autocomplete dropdown showing previous queries, persisted locally.
- **Offline Caching & Favorites**: Bookmark movies as favorites, enabling offline reading for detail cards using Room SQLite database.
- **Smooth Navigation**: Clean UX using `BottomNavigationView` and bottom sheet dialogs (`BottomSheetDialogFragment`).
- **Modern Theme Toggle**: Instant, saved light/dark mode transitions via `SharedPreferences`.
- **Social Sharing**: Share movie titles and synopses with others.

---

## Technical Stack & Libraries
- **Language**: Java (JDK 8 compatible)
- **Framework**: Android SDK
- **Database**: Room Persistence Library (SQLite)
- **Image Loader**: Picasso
- **UI Architecture**: Material Design Components (CardView, RecyclerView, BottomNavigationView, BottomSheetDialogFragment)
- **Networking**: `HttpURLConnection` for RESTful API requests
- **JSON Parsing**: Native `org.json` package

---

## Setup & Run Instructions

### Prerequisites
- Android Studio Koala / Jellyfish (or newer)
- Android SDK 34 (Compile version)
- Active OMDb API Key (Already bundled in code, or obtain one from [omdbapi.com](http://www.omdbapi.com/))

### Steps to Run
1. Clone this repository:
   ```bash
   git clone https://github.com/bennypepper/reelist-moviesearch-app.git
   ```
2. Open Android Studio and select **Open** (choose the root directory of this repository).
3. Let Gradle build and download dependencies.
4. Run the application on an emulator or a physical device running Android 7.0 (API level 24) or higher.

---

## Repository Structure
- [app/](file:///c:/Users/Benny%20Pepper/OneDrive%20-%20Ma%20Chung%20University/College%20Docs/Classes/Semester%205/Pemrograman%20Mobile/Movie%20Search%20Final%20Project/app): Source files of the application including Java code, layouts, and resource assets.
- [releases/](file:///c:/Users/Benny%20Pepper/OneDrive%20-%20Ma%20Chung%20University/College%20Docs/Classes/Semester%205/Pemrograman%20Mobile/Movie%20Search%20Final%20Project/releases): Contains the pre-compiled `MovieSearch.apk` binary.
- [build.gradle.kts](file:///c:/Users/Benny%20Pepper/OneDrive%20-%20Ma%20Chung%20University/College%20Docs/Classes/Semester%205/Pemrograman%20Mobile/Movie%20Search%20Final%20Project/build.gradle.kts): Project-level build script.
- [settings.gradle.kts](file:///c:/Users/Benny%20Pepper/OneDrive%20-%20Ma%20Chung%20University/College%20Docs/Classes/Semester%205/Pemrograman%20Mobile/Movie%20Search%20Final%20Project/settings.gradle.kts): Gradle settings file.
- [gradle.properties](file:///c:/Users/Benny%20Pepper/OneDrive%20-%20Ma%20Chung%20University/College%20Docs/Classes/Semester%205/Pemrograman%20Mobile/Movie%20Search%20Final%20Project/gradle.properties): Gradle properties file.

---

## License
This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.
