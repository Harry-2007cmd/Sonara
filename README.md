# Sonara

Sonara is an offline-first, private Android music player for locally downloaded music. It imports a user-selected folder via the Storage Access Framework, indexes audio files in place (without copying), and provides full background playback with a Media3-backed media session, queue management, playlists, and local library browsing. No backend, no accounts, and no internet connection are required.

## Features

- **Library:** folder import without copying files, rescan, browsing by songs, artists, albums, genres and styles, or folders, search, sorting (title, artist, recently added), multi-select, song tags and album art.
- **Playback:** play/pause, next/previous, seek, shuffle or repeat, mini player, full Now Playing screen with a swipe-up lyrics and explicit upcoming-queue panel, background playback with notification and lock screen controls, pause on headphone unplug.
- **Lyrics:** local-only lyrics in the Now Playing panel from a matching `.lrc` sibling file or embedded ID3v2 USLT/SYLT and Vorbis `LYRICS`/`UNSYNCEDLYRICS` tags; synced lines highlight and auto-scroll. Nothing is fetched from the network.
- **Sound:** gentle bass/treble EQ (105 Hz and 10 kHz shelves, default +2.0 dB / +1.5 dB, adjustable ±6 dB) and automatic per-song loudness normalization to −18 LUFS with a −1 dBFS peak ceiling. Both are on by default and adjustable in Settings → Sound. ReplayGain/R128 tags are used when present; untagged tracks are analyzed on-device with EBU R128 while charging.
- **Queue:** play next, add to queue, reorder, remove, restored after restart. Each song appears once.
- **Playlists:** create, rename, delete, add and remove songs, save the queue as a playlist.
- **Song management:** hide and restore songs, or delete files permanently.
- **Recommendations (on device):** Home suggestions from listening history, style chips, Next up, and style tagging for songs without a genre.
- **First-run setup:** optional name for the Home greeting, folder import, style picks that seed the first recommendations, and a review of sound defaults; editable later in Settings → Recommendations.
- **Themes and wallpapers:** Warm Terracotta, Frost Glass, Midnight Glass, Aurora, and System colors themes with light/dark palettes (System colors uses Material You on Android 12+). The built-in wallpaper picker offers the theme background, four static scenes, two live scenes, and seven 3D scenes; custom image (JPG/PNG/WebP) and muted looping video (MP4/WebM) wallpapers can be imported to app-private storage. Live, video, and 3D wallpaper motion pauses when the app is in the background or battery saver is on.
- **Look and privacy:** themes and wallpapers render only inside Sonara; works offline with no account or server.

## Status

- **Phase 1 (Playable MVP): implemented.** Folder import (SAF), incremental scanning, local library (songs/artists/albums/genres/folders), search/sort, background playback with notification controls, queue reorder/persistence, and playlists.
- **Phase 2 (categorization upgrade): implemented.** ID3v2/ID3v1 fallback for thin platform tags, on-device style/energy classification for untagged tracks, and a unified Genres & Styles library tab.
- **Phase 3 (on-device recommendations): implemented.** Local play-event logging (play/skip/complete), deterministic on-device embeddings, DataStore-backed re-ranking weights, cold-start diversity fallback, and Home sections for recommendations, style chips, and Next up.
- **UI and appearance: implemented.** Warm Terracotta default theme plus Frost Glass, Midnight Glass, Aurora, and System colors themes with light/dark palettes; preinstalled static/live/3D wallpapers and private custom image/video wallpapers; immersive Now Playing with lyrics/queue panel, mini player, and bottom navigation.
- **Playback lifecycle: fixed.** Audio continues while the app is in the background or the screen is asleep, and stops immediately when Sonara leaves the Recent apps list (swipe away, Clear all, Force stop, or system cleanup). The queue and position are saved on removal and reopen paused.

### Performance notes

- ID3 fallback reads only the tag header and tail instead of copying whole audio files to a temp file.
- The playback progress ticker runs only while audio is playing, and identical player states are not emitted.
- Recommendation ranking runs off the main thread, uses a lightweight song-count query for the empty state, and ignores unchanged results.
- Listening-feedback weight updates are batched into a single DataStore write.
- Style classification results and indexed songs are written in batches.
- Queue state is persisted with a 300 ms debounce, flushed immediately on app-task removal, and the in-app `MediaController` is released so the foreground service can be destroyed cleanly.

See [`offline-ai-music-player-plan.md`](offline-ai-music-player-plan.md) for the full build plan and decisions.

## Tech stack

| Area | Choice | Version (from `gradle/libs.versions.toml`) |
| --- | --- | --- |
| Language | Kotlin | 2.4.21 |
| Build | Android Gradle Plugin / Gradle wrapper | AGP 9.5.3 / Gradle 9.9.4 |
| UI | Jetpack Compose + Material 3 (Compose BOM) | BOM 2026.12.00 |
| XML theme | Material Components | 1.14.0 |
| Navigation | Navigation Compose | 2.10.2 |
| Playback | Media3 (ExoPlayer + MediaSession) | 1.11.1 |
| Database | Room (KSP) | 2.8.5 (KSP 2.3.15) |
| DI | Hilt (+ AndroidX Hilt) | 2.61 / 1.4.0 |
| Background work | WorkManager | 2.12.0 |
| Preferences | DataStore (Preferences) | 1.3.0 |
| Images | Coil Compose | 2.7.0 |
| On-device intelligence | Local style classifier + embedding re-ranker | built-in |
| Coroutines | kotlinx-coroutines | 1.10.2 |
| Min / Target / Compile SDK | Android API | 26 / 37 / 37.2 |

## Build and run

1. Open the project root (the folder you cloned) in the latest Android Studio.
2. Install Android SDK Platform 37.2 and Build-Tools 37.0.0.
3. Use a **JDK 17+** toolchain (AGP 9.5 requires JDK 17 or newer). The project uses the Gradle wrapper (`9.9.4`).
4. Sync Gradle and run the `app` configuration on an Android device or emulator running **API 26+**.

Command line (PowerShell, from the project root):

```powershell
# Only needed if Gradle cannot find your Android SDK:
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

.\gradlew.bat :app:assembleDebug      # APK -> app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat :app:installDebug       # build + install on a connected device/emulator
.\gradlew.bat test                    # JVM unit tests
.\gradlew.bat connectedAndroidTest    # instrumented tests (device/emulator required)
```

> **Note:** if `sdk.dir` in `local.properties` points to a folder that does not exist, either update it or set `ANDROID_HOME` as shown above. Add `--offline` to any Gradle command to use cached dependencies only.

## Continuous integration

`.github/workflows/ci.yml` runs on pull requests and pushes to `main`. It validates the Gradle wrapper, sets up JDK 17 (Temurin) with Gradle caching, and runs `sh gradlew :app:testDebugUnitTest --no-daemon`. The workflow has read-only repository permissions (`contents: read`), uses no secrets, and pins all actions to full commit SHAs.

## How to use

1. Launch Sonara. The one-time setup asks for an optional name, offers a folder import, lets you pick favourite styles, and confirms the sound defaults; every step is skippable. No permissions are requested on launch; notification permission is asked only when you import a folder.
2. Pick a folder via the system folder picker (SAF) during setup or later in **Settings -> Import music folder**. Read and write URI permissions are persisted so the folder can be rescanned and songs can be permanently deleted.
3. Trigger a rescan from Settings when you add or remove files.
4. Browse and play from **Home** or **Library** (Songs / Artists / Albums / Genres / Folders), or use search.
5. Use the mini/full player for playback controls; on Now Playing, swipe up or tap the handle to open the lyrics and explicit upcoming-queue panel. Manage the queue (reorder/remove), create playlists, and control playback from the system notification/background session. Playback continues in the background and with the screen off, and stops when the app is removed from Recent apps.
   - **Repeat** cycles Off → Repeat all → Repeat one (icon with a "1").
   - **Shuffle** and **Repeat** are exclusive: turning one on turns the other off.
   - **Play next** moves a song that is already queued; **Add to queue** skips it.
6. Use the song overflow menu (or multi-select in Library) to remove a song from the queue or a playlist, **Hide from library** (kept out of library, playlists, queue, and future rescans; restore from Settings -> Hidden songs, which also brings it back to its playlists), or **Delete permanently** (deletes the audio file from the device and cleans up library/playlist/feature references). If the file cannot be deleted, the song stays in the library.
7. In **Settings -> Recommendations**, edit your name and music taste, enable on-device recommendations, and rebuild style tags. Home then greets you by name and shows local recommendations, style chips, and Next up suggestions.
8. In **Settings -> Appearance**, choose a theme and a wallpaper, or import and remove your own static image or live video wallpaper.

## Permissions

| Permission | Why it is requested |
| --- | --- |
| `READ_MEDIA_AUDIO` (Android 13+) / `READ_EXTERNAL_STORAGE` (Android 12 and below) | Read audio files from device storage for indexing and playback metadata. |
| `POST_NOTIFICATIONS` (Android 13+) | Show the playback notification and media controls while music plays in the background. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Run playback as a foreground media service so audio continues reliably when the app is in the background. |
| `WAKE_LOCK` | Keep playback running without interruption when the device is idle. |

The selected music folder is accessed through a persisted SAF tree URI (`ACTION_OPEN_DOCUMENT_TREE`); Sonara indexes files in place and does not copy your library.

## Architecture overview

```text
app/src/main/java/dev/sonara/player/
├── MainActivity.kt / SonaraApplication.kt  # Activity entry point and Hilt application
├── appearance/                         # Theme catalog, wallpaper catalog/policy/store
├── audio/                              # Biquad EQ, DSP core/processor, EBU R128 loudness
├── data/
│   ├── db/                             # Room database, DAOs, entities
│   ├── metadata/                       # MediaMetadataRetriever + ID3 fallback + art cache
│   ├── indexer/                        # SAF folder scan / indexing
│   ├── classifier/                     # On-device style/energy classifier
│   ├── loudness/                       # ReplayGain/R128 tag reader, on-device loudness analysis
│   ├── lyrics/                         # Local .lrc / embedded lyric parser and repository
│   ├── model/                          # Domain and UI models
│   ├── recommendation/                 # Local embeddings, re-ranking, feedback weights
│   ├── prefs/                          # DataStore preferences
│   └── repository/                     # Repository layer
├── work/                               # WorkManager index, style and loudness workers
├── di/                                 # Hilt modules
├── playback/                           # PlaybackService, player controllers, notification provider, sound settings
├── ui/
│   ├── SonaraApp.kt / SonaraViewModel.kt  # Navigation shell, mini player and shared UI state
│   ├── home/                           # Greeting, Home sections, style chips, Next up
│   ├── library/                        # Library screens, dialogs, view models
│   ├── onboarding/                     # Skippable first-run setup
│   ├── player/                         # Full-screen Now Playing and lyrics/queue panel
│   ├── playlists/                      # Playlist screens
│   ├── search/                         # Search screen
│   ├── settings/                       # Import, preferences, appearance and WorkManager triggers
│   ├── components/                     # Shared song rows, setting cards and artwork
│   ├── theme/                          # Material 3 palettes, typography and shapes
│   └── wallpaper/                      # Static, live, custom-video and OpenGL 3D wallpapers
└── util/                               # Pure helpers (Fingerprint, QueueOps, notification permission)
```

**Data model (summary):** `Song` (document URI, metadata, duration/size, fingerprint, availability, hidden flag), normalized `Artist`/`Album`/`Genre` groupings, `Playlist` + `PlaylistSong` (ordered), `QueueSnapshot` (queue, index, shuffle/repeat, position, explicitly queued song IDs), DataStore for imported tree URIs and preferences, plus `PlayEvent`, `AudioFeature`, and `TrackLoudness` entities for on-device recommendations and loudness normalization. Hidden songs remain in `songs` with `isHidden = 1` so rescans ignore them, and they are omitted from library/search/group/playlist/queue queries.

### Playback lifecycle

`PlaybackService` is a Media3 `MediaSessionService` foreground service (`foregroundServiceType="mediaPlayback"`) that owns a single `ExoPlayer` with `USAGE_MEDIA` / `AUDIO_CONTENT_TYPE_MUSIC` and audio-becoming-noisy handling. `SonaraViewModel` connects to it through a singleton `SonaraPlayerController` holding a `MediaController`.

The service stays exported (`android:exported="true"` with the `MediaSessionService` intent filter), but `onGetSession` only returns the session to controllers from Sonara's own package or to controllers Media3 marks as trusted (for example system media controls). Other apps receive `null` and cannot control playback. The custom notification provider (`SonaraMediaNotificationProvider`) applies the current theme accent while keeping Media3's media notification.

Media3's default `MediaSessionService.onTaskRemoved()` intentionally keeps audio playing when a session is active and the task is removed — which on some manufacturer Android skins leaves the service and notification alive after swiping the app away from Recent apps. `PlaybackService` overrides `onTaskRemoved()` (without calling `super`, as Media3 documents for this case) to:

1. Flush the current queue snapshot (song IDs, index, shuffle/repeat, position) to Room, stop and clear the in-app `MediaController`, and release its binding (`PlayerController.onAppTaskRemoved()`).
2. Pause, release the `MediaSession` (which cancels the media notification and lock-screen controls) and `ExoPlayer`, call `stopForeground(STOP_FOREGROUND_REMOVE)`/cancel the Media3 notification id, and `stopSelf()`.

`MainActivity.onDestroy()` also runs the same stop when the activity is truly finishing (`isFinishing && !isChangingConfigurations`), then calls `stopService(PlaybackService)`. This is a backup for OEM skins that skip `Service.onTaskRemoved()` on a Recent-apps swipe. Releasing the controller first ensures no bound client keeps the service alive. `MediaController.Listener.onDisconnected()` resets the singleton controller so reopening Sonara reconnects, restores the queue at the saved position, and stays paused. Pressing Home, turning the screen off, or a configuration change does **not** finish the activity and does **not** stop playback, so background playback continues. Force stop and process kills stop audio at the OS level.

### Caching and persistence

| Layer | Mechanism | Details |
| --- | --- | --- |
| Album art (disk) | `ArtCache` | Extracted embedded artwork is written to `filesDir/art/<fingerprint>.jpg` (path stored on `SongEntity.artPath`); skips rewriting if size matches, rejects path-separator characters, `clear()` deletes all `.jpg` entries. |
| Library / queue / features (disk) | Room (`sonara.db`, v4) | 8 entities with indices on `fingerprint` (unique), `artist`, `album`, playlist position; `Flow`-based DAOs; batched upserts (100–200 rows); `queue_meta` seeded on create; migration 1→2 adds `songs.isHidden`, 2→3 adds `track_loudness` (per-song gain/peak/source for normalization), and 3→4 adds `queue_meta.explicitSongIds` (songs explicitly queued with Play next / Add to queue). |
| Settings & sound (disk) | DataStore Preferences (`sonara_prefs`) | SAF tree URIs, selected theme and wallpaper IDs, AI toggle, profile/onboarding (name, preferred styles), serialized re-ranking weights (batched via `adjustWeights`), and Sound settings (EQ on/off, bass/treble dB, normalization on/off). Imported custom wallpapers are stored as files in app-private no-backup storage. |
| Audio bytes | **None** | No `CacheDataSource` / `SimpleCache` for ExoPlayer; audio streams directly from SAF document URIs and library files are never copied. |
| Images (memory/disk) | Coil Compose defaults | Not customized in code; Coil's default memory/disk caches handle decoded artwork from `artPath`. |
| Network / HTTP | **None** | Offline-only app; no OkHttp, no HTTP cache, no network calls. |
| Indexing (in-memory) | `HashSet` of fingerprints | `FolderIndexer` loads known fingerprints once per scan, and marks the files it sees as available again. A file is marked unavailable when playback of it fails. |
| Recommendations (in-memory) | `Map` lookups + deterministic embeddings | 64-byte hashes from `StyleClassifier` (FNV-1a style hashing), cached in `audio_features`, combined with last 200 `PlayEvent` rows and DataStore weights on `Dispatchers.Default`; `distinctUntilChanged()` suppresses identical results. |
| UI state | `StateFlow` + `WhileSubscribed(5_000)` | ViewModels keep flows active for 5 s after the last subscriber; `publish()` avoids re-emitting equal `PlayerUiState`; 500 ms position ticker only while playing; 300 ms debounce on queue writes. |

Not used: LRU/TTL caches, custom eviction for `ArtCache`, `SharedPreferences`, Coil `ImageLoader`/`DiskCache` tuning, ExoPlayer `SimpleCache`/`DownloadManager`, OkHttp/HTTP caching, Room FTS, or periodic work. `WorkManager` uses unique-name work with `ExistingWorkPolicy.KEEP` to deduplicate index/style/loudness scans; only the loudness scan (`sonara_loudness`) is constrained to charging + battery not low.

## Testing

```powershell
.\gradlew.bat test                    # 75 JVM unit tests
.\gradlew.bat :app:testDebugUnitTest  # debug variant only
.\gradlew.bat connectedAndroidTest    # 1 instrumented test (device/emulator required)
```

**JVM unit tests (`app/src/test/java`)**

| File | Tests | Covers |
| --- | --- | --- |
| `util/FingerprintTest.kt` | 4 | SHA-256 fingerprint determinism, sensitivity to URI/size/name, lowercase hex ≤ 40 chars, blank display name |
| `util/QueueOpsTest.kt` | 9 | `insertAt`, `remove`, `removeByIds`, `notIn`, `move` boundary/invalid indices, `ensureUniqueById` deduplication and identity preservation, explicit upcoming queue filtering |
| `data/classifier/StyleClassifierTest.kt` | 4 | Tagged genre confidence, folder-token style inference, deterministic 64-byte embedding, exposed onboarding style list |
| `data/recommendation/OnDeviceRecommenderTest.kt` | 5 | Similar-style ranking after a completed play, AI disabled ignoring history, diverse cold-start selection, chosen styles boosting cold start, learned history outranking chosen styles |
| `data/prefs/AppPrefsTest.kt` | 3 | Profile/onboarding defaults, name trim and 40-character cap, style trimming and blank removal |
| `ui/home/GreetingTest.kt` | 2 | Time-of-day greeting with trimmed name, blank-name and hour-boundary fallbacks |
| `audio/BiquadTest.kt` | 4 | Low/high shelf frequency response, identity passthrough, unity at 0 dB |
| `audio/EbuR128Test.kt` | 7 | Stereo/mono 1 kHz loudness calibration at 48 kHz and 44.1 kHz, silence/short clips, relative gate, gain/peak policy, extreme-gain clamping |
| `audio/DspCoreTest.kt` | 6 | Unity passthrough, capped normalization gain, auto headroom preventing clipping, gain ramp smoothness, reset snap, extreme gain stability |
| `data/loudness/ReplayGainTagsTest.kt` | 6 | ID3v2.3/2.4 TXXX parsing, Vorbis comments, ReplayGain preference over R128, R128 reference conversion, malformed/truncated/huge-length input safety |
| `appearance/AppearanceModelsTest.kt` | 9 | Theme catalog uniqueness/fallbacks, legacy dynamic-color resolution, WCAG text contrast for every theme in light/dark and worst-case wallpaper scrims, glass translucency, notification accent resolution, opt-in default wallpaper, 7 preinstalled 3D scenes, custom-file fallback, resolver state |
| `appearance/WallpaperPolicyTest.kt` | 6 | Strict per-kind MIME allowlists, safe deterministic custom filenames, size limits, image dimension/decompression-bomb limits, bounded stream copy, color math mixing/compositing |
| `data/lyrics/LyricsParserTest.kt` | 6 | LRC timestamp/offset/multi-stamp parsing, active-line lookup, unsynced Hinglish/Devanagari preservation, metadata-only rejection, ID3v2 USLT extraction, millisecond SYLT preference, Vorbis comment tags |
| `data/metadata/Id3ReaderApicTest.kt` | 2 | APIC parsing with Latin-1 and UTF-16 description terminators; image data starts after the description terminator |
| `playback/PlaybackServiceAccessTest.kt` | 2 | Own-package controllers accepted regardless of trust flag; foreign controllers accepted only when Media3 marks them trusted |

**Instrumented tests (`app/src/androidTest/java`)**

| File | Tests | Covers |
| --- | --- | --- |
| `playback/PlaybackServiceInstrumentedTest.kt` | 1 | `MediaController` connects to `PlaybackService.sessionToken` within 5 s and exposes valid controller state |

Instrumented tests require a connected device or emulator.

## Known limitations

- The imported folder must remain available; if it is moved/deleted or permission is revoked, re-import/relocate the folder. Permanent delete requires write access to the SAF folder; folders imported by older builds with read-only permission must be re-imported once before deleting files.
- No tag editing, hi-res/bit-perfect output, Android Auto, streaming, or accounts. Playback runs through a 16-bit audio sink with the EQ/normalization DSP stage.
- The on-device classifier and ranker use deterministic local embeddings rather than a bundled pretrained TFLite artifact; no model download or network access is required.
- Unsupported or corrupt files are indexed but marked unavailable and should not crash the queue.
- Tests require a valid Android SDK path (`local.properties` / `ANDROID_HOME`).
