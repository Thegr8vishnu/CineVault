# CineVault — Local Media Library for Android

A local media library that scans the videos already on your phone, matches them
with **TMDB** metadata (posters, backdrops, plots, cast & crew, ratings, year,
country, genres), organises them into a clean catalogue, and plays everything
inside the app with a full-featured **Media3 / ExoPlayer** player.

- **Package:** `com.cinevault.app` · **Min Android:** 8.0 (API 26) · **Target:** Android 15 (API 35) · **Version:** 2.0.0
- **Stack:** Kotlin + Jetpack Compose (Material 3), Room, Coil, OkHttp, Media3 ExoPlayer + LibVLC fallback engine

## What's new in 2.0.0

- **Universal playback (MX Player/VLC-style):** ExoPlayer/MediaCodec first; if a codec fails
  (4K HEVC profiles, E-AC3/DTS audio, AV1…), playback automatically retries in **LibVLC**
  without leaving the player. Engine is selectable in Settings → Player (Auto/ExoPlayer/VLC).
  Files are handed to LibVLC via an open FileDescriptor so SAF/MediaStore URIs work under scoped storage.
- **Subtitles fixed:** the duplicate line (built-in + custom rendering) is gone — exactly one
  styled subtitle line, with the built-in subtitle view hidden in Exo mode and LibVLC's own
  rendering in VLC mode.
- **Season/episode formatting:** zero-padded `S01 · E01` chips everywhere (details header no
  longer wraps), `S01 E02` poster badges, `E01` episode rows, player title `S01 · E01 · 2011`.
- **Home grouping:** hero carousel and Recently Added collapse TV episodes into a single show
  entry (3 episodes = 1 card), like the reference app.
- **Smoothness:** window now prefers the device's highest refresh rate (up to 120 Hz),
  seek-bar position polling is isolated so playback ticks don't recompose the whole player,
  screen switching no longer cross-fades (double composition), poster rows use stable LazyRow
  keys, and Coil gets sized memory/disk caches.
- **Design pass** matching the provided VidHub reference screens: centred hero (title/meta/plot/
  ratings), “Files” library pill with Rescan/Edit menu, 4-tab bottom bar
  (Home · Files · Library · Settings). Implemented in this codebase's own Compose UI —
  no assets or code were copied from the reference APK.

## Install (ready-built APK)

`CineVault-v2.0.0-debug.apk` (in this folder; v1.0.0 is kept as `CineVault-v1.0.0-debug.apk`) — copy it to the phone and open it,
or install over USB:

```powershell
adb install -r CineVault-v2.0.0-debug.apk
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

**Player** (Media3 ExoPlayer + LibVLC fallback, hardware decoding where supported)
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
- Codec coverage: ExoPlayer/MediaCodec first; on any playback error the player retries once
  in LibVLC (HEVC/AV1/VP9, E-AC3/DTS/TrueHD, ASS/PGS subs…), which is the MX/VLC model. Extreme
  cases (e.g. software-decoding 4K60 HEVC on a weak device) can still drop frames; truly
  unsupported files get the external-player fallback. Note: LibVLC is GPL/LGPL — see
  videolan.org/vlc for licensing if you redistribute.
- The “Servers” tab in the reference app is replaced by **Library/Search** —
  this build is local-files only, by design.
- This product uses the TMDB API but is not endorsed or certified by TMDB.
