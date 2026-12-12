# CineVault — Local Media Library for Android

A local media library that scans the videos already on your phone, matches them
with **TMDB** metadata (posters, backdrops, plots, cast & crew, ratings, year,
country, genres), organises them into a clean catalogue, and plays everything
inside the app with a full-featured **Media3 / ExoPlayer** player.

- **Package:** `com.cinevault.app` · **Min Android:** 8.0 (API 26) · **Target:** Android 15 (API 35)
- **Stack:** Kotlin + Jetpack Compose (Material 3), Room, Coil, OkHttp, Media3 ExoPlayer

## Install (ready-built APK)

`CineVault-v1.0.0-debug.apk` (in this folder) — copy it to the phone and open it,
or install over USB:

```powershell
adb install -r CineVault-v1.0.0-debug.apk
```

> **Xiaomi / MIUI note:** `adb install` fails with `INSTALL_FAILED_USER_RESTRICTED`
> until you enable **Settings → Additional settings → Developer options →
> “Install via USB”**, then tap **Install** on the phone when prompted. If that
> toggle is greyed out, sign in to a Mi Account and insert a SIM. Alternatively,
> just copy the APK to the phone and tap it in a file manager.

## First run

1. Grant **Videos / Media** permission (or pick a folder with the system picker).
2. CineVault scans your library and shows the home screen (hero carousel,
   Continue Watching, Recently Added, Movies, TV Shows).
3. **Add your free TMDB key** in Home banner / Settings → TMDB. Without a key the
   library still works, using video thumbnails and file names.
4. After saving the key, tap **Fetch metadata** — matching runs automatically
   after each scan if enabled. Wrong match? Open the title → ⋯ → **Fix match…**
   and pick the correct TMDB entry.

### Getting a TMDB key (free, ~1 minute)

1. Create an account at [themoviedb.org](https://www.themoviedb.org/).
2. Go to **Settings → API** and copy the **API Key (v3)**.
3. Paste it in CineVault → Settings → TMDB API key → **Save key** → **Test key**.

Optional: an [OMDb](https://www.omdbapi.com/) key in Settings enables real
**IMDb ratings** next to the TMDB score. (Rotten Tomatoes scores from your
reference screenshots have no free API, so they are not faked — only ratings we
actually fetched are shown.)

## Features

**Library**
- MediaStore scan + optional SAF folders (Settings → Folders) for files the
  MediaStore hasn't indexed; samples/trailers and files under your minimum-size
  setting are skipped.
- Smart file-name parsing (year, `S01E02`, `1x02`, quality/codec junk removal).
- TMDB matching with title+year scoring — low-confidence files stay *Unmatched*
  instead of getting a stranger's poster. Manual **Fix match** picker included.
- Home: auto-rotating hero carousel, Continue Watching, Recently Added, Movies,
  TV Shows (episodes grouped into series), Favorites, Needs Matching.
- Bottom bar: **Home · Files · Library · Search · Settings**. Files groups
  videos by folder; Library has filters (Movies/TV/Continue/Favorites/Watchlist/
  Unmatched), text search and sorting (recent, title, year, rating, size, duration).

**Details page** (like your second reference)
- Backdrop header with title, ★ rating, date, country, genres, age-certification
  badge, file size/duration/resolution.
- Big Play / **Resume** button with progress bar and “Start over”.
- Favorite, Watchlist, and Fix-match (flag) actions; overflow menu with
  rematch, share, trailer (YouTube) and mark-unwatched.
- Synopsis, TMDB/IMDb ratings, tagline, **Cast & Crew** row (director first,
  then cast with photos and character names), season/episode browser with stills
  and per-episode progress, genre chips, full details table, file info, and
  **More Like This** (local matches open directly; others preview from TMDB).

**Player** (Media3 ExoPlayer, hardware decoding)
| Gesture / control | Action |
|---|---|
| Swipe ◀ ▶ | Seek (live preview with time delta) |
| Swipe left edge | Brightness |
| Swipe right edge | Volume |
| Double-tap left / right | Back / forward (5–20 s, configurable) |
| Double-tap centre / tap | Play-pause / show-hide controls |
| Long-press | 2× speed while held |
| Buttons | Skip ±, next episode, subtitle & audio track sheets, speed (0.25–3×), fit/fill/zoom, lock controls, rotate, Picture-in-Picture |

- Embedded subtitle **and audio** track selection, plus automatic sidecar
  `.srt/.vtt/.ass` files sitting next to the video; subtitle size is adjustable.
- Resume playback everywhere (progress saved every 5 s and on exit), mark
  finished at 95%, auto-play next episode with an “Up next” countdown.
- Errors explain codec problems and offer **Open externally** as a fallback.
- The player also registers as a system “open video with” app.

**Privacy:** files never leave the device. Only parsed titles/years are sent to
TMDB (and IMDb ids to OMDb, if you add a key). All metadata is cached in a local
Room database, so the library works offline after matching.

## Build from source

Requirements: **JDK 17** and **Android SDK 35** (platforms + build-tools).

```powershell
# point JAVA_HOME at a JDK 17 and ANDROID_HOME at your SDK, then:
.\gradlew.bat assembleDebug
# APK → app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat lintDebug   # passes (UnsafeOptInUsageError disabled for Media3, see build.gradle.kts)
```

Optional: bake a key into your own build instead of entering it in Settings —
edit `TMDB_API_KEY` / `OMDB_API_KEY` in `app/build.gradle.kts` (`defaultConfig`).

## Project layout

```
app/src/main/java/com/cinevault/app/
├── MainActivity.kt          # navigation, permission + onboarding flow
├── CineVaultApp.kt          # app entry, Coil (video-frame thumbnails) setup
├── data/
│   ├── local/               # Room (LocalVideo), DAOs, SettingsStore
│   ├── scan/                # MediaStore + SAF folder scanner, file-name parser
│   ├── tmdb/                # TMDB/OMDb client, models, matcher, season episodes
│   └── repo/                # LibraryRepository (scan → match → cache)
├── ui/
│   ├── theme/  components/  # dark cinema theme, poster cards, hero pieces
│   ├── player/              # PlayerActivity: gestures, tracks, PiP, seek bar
│   └── screens/             # Home, Details, Library, Files, Search, Settings, Onboarding
└── util/Formatters.kt
```

## Notes & limitations

- **Missing-match files are kept, not hidden** — they show thumbnails until matched.
- Codec/container support (e.g. some AV1/HEVC profiles, DTS audio) follows what
  the device decoders + Media3 support; unsupported files get the external-player fallback.
- The “Servers” tab in the reference app is replaced by **Library/Search** —
  this build is local-files only, by design.
- This product uses the TMDB API but is not endorsed or certified by TMDB.
