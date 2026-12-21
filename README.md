# Sonara

Sonara is an offline-first, private Android music player for locally downloaded music. It imports a user-selected folder via the Storage Access Framework, indexes audio files in place (without copying), and provides full background playback with a Media3-backed media session, queue management, playlists, and local library browsing. No backend, no accounts, and no internet connection are required.

## Status

- **Phase 1 (Playable MVP): implemented.** Folder import (SAF), incremental scanning, local library (songs/artists/albums/genres/folders), search/sort, background playback with notification controls, queue reorder/persistence, and playlists.
- **Phase 2 (categorization upgrade): implemented.** ID3v2/ID3v1 fallback for thin platform tags, on-device style/energy classification for untagged tracks, and a unified Genres & Styles library tab.
- **Phase 3 (on-device recommendations): implemented.** Local play-event logging (play/skip/complete), deterministic on-device embeddings, DataStore-backed re-ranking weights, cold-start diversity fallback, and Home sections for recommendations, style chips, and Next up.

### Performance notes

- ID3 fallback reads only the tag header and tail instead of copying whole audio files to a temp file.
- The playback progress ticker runs only while audio is playing, and identical player states are not emitted.
- Recommendation ranking runs off the main thread, uses a lightweight song-count query for the empty state, and ignores unchanged results.
- Listening-feedback weight updates are batched into a single DataStore write.
- Style classification results and indexed songs are written in batches.

See [`offline-ai-music-player-plan.md`](offline-ai-music-player-plan.md) for the full build plan and decisions. See [`UI_DESIGN_HANDOFF.md`](UI_DESIGN_HANDOFF.md) for the screen-by-screen feature brief to give to a designer.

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
| Images | Coil Compose + Palette | 2.7.0 / 1.0.0 |
| On-device intelligence | Local style classifier + embedding re-ranker | built-in |
| Coroutines | kotlinx-coroutines | 1.10.2 |
| Min / Target / Compile SDK | Android API | 26 / 37 / 37.2 |

## Build and run

1. Open the project root (`D:\OpenCode\Sonara`) in the latest Android Studio.
2. Install Android SDK Platform 37.2 and Build-Tools 37.0.0.
3. Use a **JDK 17+** toolchain (AGP 9.5 requires JDK 17 or newer). The project uses the Gradle wrapper (`9.9.4`).
4. Sync Gradle and run the `app` configuration on an Android device or emulator running **API 26+**.

> **Note:** A local Android SDK is configured through `local.properties`. `:app:assembleDebug` and `:app:testDebugUnitTest` pass (16 unit tests); instrumented tests still require a connected device/emulator.

## How to use

1. Launch Sonara and grant the requested permissions.
2. Go to **Settings -> Import music folder** and pick a folder via the system folder picker (SAF). The URI permission is persisted so the folder can be rescanned.
3. Trigger a rescan from Settings when you add or remove files.
4. Browse and play from **Home** or **Library** (Songs / Artists / Albums / Genres / Folders), or use search.
5. Use the mini/full player for playback controls; manage the queue (reorder/remove), create playlists, and control playback from the system notification/background session.
6. In **Settings -> On-device intelligence**, enable AI recommendations and rebuild style tags. Home then shows local recommendations, style chips, and Next up suggestions.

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
├── MainActivity.kt / SonaraApp.kt      # Entry point and app shell
├── data/
│   ├── db/                             # Room database, DAOs, entities
│   ├── metadata/                       # MediaMetadataRetriever + ID3 fallback + art cache
│   ├── indexer/                        # SAF folder scan / indexing
│   ├── classifier/                     # On-device style/energy classifier
│   ├── recommendation/                 # Local embeddings, re-ranking, feedback weights
│   ├── prefs/                          # DataStore preferences
│   └── repository/                     # Repository layer
├── work/                               # WorkManager index + style workers
├── di/                                 # Hilt modules
├── playback/                           # Media3 PlaybackService + session
├── ui/
│   ├── library/                        # Library screens and view models
│   ├── player/                         # Mini/full player UI
│   └── theme/                          # Material 3 theming
└── util/                               # Pure helpers (e.g., Fingerprint, QueueOps)
```

**Data model (summary):** `Song` (document URI, metadata, duration/size, fingerprint, availability), normalized `Artist`/`Album`/`Genre` groupings, `Playlist` + `PlaylistSong` (ordered), `QueueState` (queue, index, shuffle/repeat, position), DataStore for imported tree URIs and preferences, plus `PlayEvent` and `AudioFeature` entities for on-device recommendations.

## Testing

```powershell
.\gradlew.bat test
.\gradlew.bat connectedAndroidTest
```

- `test` runs local JVM unit tests (fingerprinting, queue ordering, style classification, and recommendation ranking).
- `connectedAndroidTest` runs instrumented tests on a connected device/emulator (requires an Android SDK and a running device).

## Known limitations

- The imported folder must remain available; if it is moved/deleted or permission is revoked, re-import/relocate the folder.
- No tag editing, lyrics, equalizer, Android Auto, streaming, or accounts.
- The on-device classifier and ranker use deterministic local embeddings rather than a bundled pretrained TFLite artifact; no model download or network access is required.
- Unsupported or corrupt files are indexed but marked unavailable and should not crash the queue.
- Instrumented tests have not been run here because no device/emulator is connected; run them locally before shipping.
