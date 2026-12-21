# Offline AI-Assisted Android Music Player — Build Plan

*Date: 2026-12-20*

## Overview

A small, private, offline-first Android app that imports a folder of downloaded music, plays it with full background playback, organizes it by artist/style/other metadata, and recommends songs from the local library using an on-device AI model. No backend, no accounts, no internet required.

## Locked decisions

| Area | Decision |
| --- | --- |
| Import | User picks a folder via `ACTION_OPEN_DOCUMENT_TREE`; persist URI permission; index files in place (no copying) |
| Metadata | `MediaMetadataRetriever` on the SAF URI first; ID3 tag read (via temp file) only to fill gaps; folder-name heuristic as last resort |
| Style | Tags first; small on-device audio classifier only for tracks with missing genre/style |
| AI | Small pretrained LiteRT dual-encoder + listening-history re-ranking; heuristic cold start; no LLM |
| Sequence | Playable MVP → categorization upgrade → AI recommendations |

## Platform & stack

- **Native Android, Kotlin, Jetpack Compose + Material 3** (native is preferred over Flutter/React Native because Media3, foreground-service rules, and LiteRT are first-class native APIs).
- **Min SDK ~26**, target latest stable Android (15/16); single activity with Navigation Compose.
- **Media3 ExoPlayer + MediaSessionService** for playback; `MediaController` in the UI layer.
- **Room + Kotlin Flow** for library/playlists/play history; **DataStore** for preferences; **Hilt** for dependency injection; **WorkManager** for folder scanning and AI feature extraction.
- **Coil + Palette** for album art and dynamic theming.

## Architecture

```text
UI (Compose + Material 3, Navigation Compose)
 ├─ Home: recommendations, recent plays
 ├─ Library: Songs / Artists / Albums / Genres / Styles / Folders
 ├─ Playlists + Search + Settings/Import
 └─ Player: mini player + full Now Playing
        │  MediaController (Flow of playback state)
        ▼
MediaSessionService (foreground service, notification, audio focus, AVRCP)
        │  ExoPlayer queue (shuffle, repeat, skip, reorder)
        ▼
Repository layer
 ├─ FolderIndexer (SAF tree walk, WorkManager, incremental)
 ├─ MetadataReader (MediaMetadataRetriever + ID3 fallback)
 ├─ Room DB (songs, artists, albums, genres/styles, playlists, queue,
 │           play events, audio features)
 └─ DataStore (prefs, imported tree URIs, re-ranking weights)
        ▼
On-device ML (phases 2–3)
 ├─ Audio classifier → genre/style/energy for untagged tracks
 └─ LiteRT dual-encoder → ranked recommendations from local library
```

## Permissions & manifest essentials

- `READ_MEDIA_AUDIO` (Android 13+) / `READ_EXTERNAL_STORAGE` (older).
- `POST_NOTIFICATIONS` (Android 13+), requested at runtime on first launch.
- `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (Android 14+).
- `MediaSessionService` declared with `android:foregroundServiceType="mediaPlayback"` and the Media3 session intent filter.
- Persist SAF tree URI with `takePersistableUriPermission` and handle revocation.

## Room data model

- `Song` — id, document URI, title, artist, album, album artist, genre/style, year, track number, duration, size, date added, folder path, art URI/path, source, fingerprint.
- `Artist`, `Album`, `Genre/Style` — normalized grouping entities.
- `Playlist`, `PlaylistSong` — playlist CRUD with ordered positions.
- `QueueState` — ordered queue, current index, shuffle/repeat, playback position; persists across app death.
- `PlayEvent` — song, event type (play/skip/complete), timestamp, completion ratio, time of day.
- `AudioFeature` — song, predicted label, confidence, embedding BLOB, energy/tempo.
- DataStore: imported folder URIs, theme/prefs, AI on/off, local re-ranking weights.

## Phase 1 — Playable MVP

1. Project setup: Kotlin, Compose, Material 3, Navigation Compose, Hilt, Room, Media3, WorkManager, Coil.
2. **Import flow**: folder picker → persist tree URI → background tree walk for audio MIME types → fingerprint-based dedupe → Room insert. Handle permission revocation and moved/deleted files with a "relocate folder" prompt.
3. **Library screens**: song list with search/sort; artist, album, genre and folder views; album art via `getEmbeddedPicture()` cached to app storage.
4. **Playback**: `MediaSessionService` with correct FGS type/permissions; media notification; mini + full player; play/pause, next/prev, seek, shuffle, repeat.
5. **Queue + playlists**: play from any view, reorder/remove queue items, persist queue state, playlist CRUD with multi-select.
6. Tests: metadata parsing, dedupe, queue ordering; instrumented test for service/notification; run on API 26, 33, and current target.

## Phase 2 — Categorization upgrade

- Read ID3 genre/year/track/embedded art for tracks where `MediaMetadataRetriever` is thin.
- Add a **small quantized LiteRT audio classifier** in WorkManager: run once per untagged track to infer style + energy, store label/confidence/embedding in Room.
- Merge into unified Genre/Style tabs; expose "Because you like this style" chips in Home.

## Phase 3 — On-device AI recommender

- Log `PlayEvent`s (play, skip, completion ratio, timestamp, time-of-day) to Room.
- Ship a few-MB pretrained dual-encoder `.tflite` (history encoder + candidate encoder); run inference on-device only.
- Maintain **local re-ranking weights** updated from play events (simple online learning in DataStore); no on-device training loop needed.
- Cold-start fallback: popularity + artist/genre diversity until enough history.
- UI: "Recommended for you", "Because you played X", "Next up" — each suggestion addable to the queue.
- Privacy: zero network calls for recommendations; model bundled with the app.

## Explicitly out of scope

Backend/upload, accounts, internet streaming, LLM chatbot, tag editing, lyrics, equalizer, Android Auto. These are possible later additions.

## Risks & mitigations

| Risk | Mitigation |
| --- | --- |
| Missing or wrong tags | `MediaMetadataRetriever` → ID3 fallback → folder-name heuristic → audio classifier |
| Large folders slow to scan | WorkManager, incremental rescan, pagination, background coroutines |
| Index-in-place breaks if folder moves/deletes | Detect missing URIs on play; offer "relocate folder" flow |
| Storage/battery cost | No file copying by default; small bundled model; classify only untagged tracks |
| Google Play foreground-service policy | Declare exact FGS type/permission and justify in Play Console |
| Cold-start recommendations | Popularity + diversity heuristics until enough play history exists |
| Unsupported/corrupt files | Index but dim them; never crash the queue |

## Next steps

This document is a plan only; no app code has been created. Switch to an implementation agent to begin Phase 1.
