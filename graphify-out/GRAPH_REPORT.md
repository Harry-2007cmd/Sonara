# Graph Report - Sonara  (2026-12-21)

## Corpus Check
- Corpus is ~33,545 words - fits in a single context window. You may not need a graph.

## Summary
- 869 nodes · 2212 edges · 50 communities (20 shown, 30 thin omitted)
- Extraction: 96% EXTRACTED · 4% INFERRED · 0% AMBIGUOUS · INFERRED: 90 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- Community 0
- Community 1
- Community 2
- Community 3
- Community 4
- Community 6
- Community 8
- Community 9
- Community 10
- Community 11
- Community 12
- Community 15
- Community 17
- Community 19
- Community 20
- Community 22
- Community 23
- Community 24
- Community 25
- Community 27
- Community 28
- Community 29
- Community 30
- Community 31
- Community 32
- Community 33
- Community 34
- Community 36
- Community 37
- Community 38
- Community 40
- Community 45
- Community 47
- Community 49

## God Nodes (most connected - your core abstractions)
1. `Song` - 92 edges
2. `MusicRepository` - 57 edges
3. `DefaultMusicRepository` - 48 edges
4. `SonaraPlayerController` - 42 edges
5. `SonaraViewModel` - 33 edges
6. `SongDao` - 29 edges
7. `PlayerController` - 28 edges
8. `AppPreferences` - 25 edges
9. `SongEntity` - 22 edges
10. `SonaraApp()` - 22 edges

## Surprising Connections (you probably didn't know these)
- `Phase 1 (Playable MVP)` --semantically_similar_to--> `Phase 1 - Playable MVP`  [INFERRED] [semantically similar]
  README.md → offline-ai-music-player-plan.md
- `Made for you card` --semantically_similar_to--> `Phase 3 - On-device AI recommender`  [INFERRED] [semantically similar]
  UI_DESIGN_HANDOFF.md → offline-ai-music-player-plan.md
- `Storage Access Framework (SAF)` --semantically_similar_to--> `Locked decisions`  [INFERRED] [semantically similar]
  README.md → offline-ai-music-player-plan.md
- `Data model (summary)` --semantically_similar_to--> `Room data model`  [INFERRED] [semantically similar]
  README.md → offline-ai-music-player-plan.md
- `Home screen` --semantically_similar_to--> `Phase 3 (on-device recommendations)`  [INFERRED] [semantically similar]
  UI_DESIGN_HANDOFF.md → README.md

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Local folder import and indexing flow** — readme_storage_access_framework, readme_permissions, readme_architecture_overview, offline_ai_music_player_plan_locked_decisions, offline_ai_music_player_plan_permissions_manifest, ui_design_handoff_settings, ui_design_handoff_empty_state [INFERRED 0.85]
- **On-device recommendation flow** — readme_play_event, readme_audio_feature, readme_phase_3_on_device_recommendations, offline_ai_music_player_plan_phase_3_on_device_ai_recommender, offline_ai_music_player_plan_on_device_ml, ui_design_handoff_recommended_for_you, ui_design_handoff_because_you_played_x, ui_design_handoff_next_up [INFERRED 0.85]
- **Three-phase delivery sequence** — readme_phase_1_playable_mvp, readme_phase_2_categorization_upgrade, readme_phase_3_on_device_recommendations, offline_ai_music_player_plan_phase_1_playable_mvp, offline_ai_music_player_plan_phase_2_categorization_upgrade, offline_ai_music_player_plan_phase_3_on_device_ai_recommender [INFERRED 0.95]

## Communities (50 total, 30 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.05
Nodes (18): AudioFeatureDao, PlayEventDao, PlaylistDao, QueueDao, SongDao, AudioFeatureEntity, CountProjection, FingerprintProjection (+10 more)

### Community 1 - "Community 1"
Cohesion: 0.06
Nodes (12): StyleClassifier, Prediction, AudioFeatureModel, PlayEventModel, Song, AppPrefs, OnDeviceRecommender, BecauseSection (+4 more)

### Community 2 - "Community 2"
Cohesion: 0.06
Nodes (15): GroupItem, DefaultMusicRepository, MusicRepository, HomeViewModel, LibraryTab, ALBUMS, ARTISTS, FOLDERS (+7 more)

### Community 3 - "Community 3"
Cohesion: 0.06
Nodes (10): FolderIndexer, AudioFile, ArtCache, MetadataReader, FolderHints, IndexResult, Fingerprint, IndexWorker (+2 more)

### Community 4 - "Community 4"
Cohesion: 0.07
Nodes (3): PlaybackServiceInstrumentedTest, MainActivity, PlaybackService

### Community 8 - "Community 8"
Cohesion: 0.12
Nodes (4): icon(), MiniPlayer(), SonaraApp(), SonaraViewModel

### Community 9 - "Community 9"
Cohesion: 0.18
Nodes (15): PlaylistInfo, EmptyState(), GroupCard(), SongArtwork(), SongRow(), AddToPlaylistDialog(), GroupDetailScreen(), LibraryScreen() (+7 more)

### Community 15 - "Community 15"
Cohesion: 0.16
Nodes (18): Bottom navigation, Empty state, Feedback, Genres & Styles unified tab, Global app shell, Group (UI data), Group card, Library screen (+10 more)

### Community 17 - "Community 17"
Cohesion: 0.22
Nodes (3): AppModule, bindMusicRepository(), bindPlayerController()

### Community 20 - "Community 20"
Cohesion: 0.26
Nodes (3): QueueOps, QueueOpsTest, Item

### Community 22 - "Community 22"
Cohesion: 0.21
Nodes (10): Next steps, On-device ML (phases 2-3), Phase 1 - Playable MVP, Phase 2 - Categorization upgrade, Phase 3 - On-device AI recommender, ID3v2/ID3v1 fallback, On-device style classifier + embedding re-ranker, Phase 2 (categorization upgrade) (+2 more)

### Community 23 - "Community 23"
Cohesion: 0.21
Nodes (6): enqueueIndex(), enqueueStyleScan(), folderDisplayName(), hasNotificationPermission(), SettingsCard(), SettingsScreen()

### Community 28 - "Community 28"
Cohesion: 0.29
Nodes (9): Architecture, Platform & stack, Room data model, Architecture overview, DataStore preferences, Media3 (ExoPlayer + MediaSession), Room database, Tech stack (+1 more)

### Community 29 - "Community 29"
Cohesion: 0.31
Nodes (4): PlayerUiState, formatDuration(), PlayerScreen(), QueueSheet()

### Community 33 - "Community 33"
Cohesion: 0.25
Nodes (7): RootRoute, Home, Library, NowPlaying, Playlists, Search, Settings

### Community 34 - "Community 34"
Cohesion: 0.43
Nodes (6): Artwork, Mini player, Next up, Now Playing screen, Player state, Queue sheet

### Community 36 - "Community 36"
Cohesion: 0.33
Nodes (6): AudioFeature, Data model (summary), PlayEvent, QueueState, Song, Song (UI data)

### Community 37 - "Community 37"
Cohesion: 0.33
Nodes (6): Because you played X, Greeting + Shuffle, Home screen, Made for you card, Recently played, Recommended for you

### Community 38 - "Community 38"
Cohesion: 0.50
Nodes (5): Offline AI-Assisted Android Music Player Build Plan, Phase 1 (Playable MVP), Sonara, Status, Product context

### Community 40 - "Community 40"
Cohesion: 0.50
Nodes (4): Permissions & manifest essentials, How to use, Permissions, Storage Access Framework (SAF)

## Knowledge Gaps
- **25 isolated node(s):** `CountProjection`, `FingerprintProjection`, `Keys`, `TITLE`, `ARTIST` (+20 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 155 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **30 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `MusicRepository` connect `Community 2` to `Community 1`, `Community 8`, `Community 10`, `Community 24`, `Community 26`?**
  _High betweenness centrality (0.006) - this node is a cross-community bridge._
- **What connects `CountProjection`, `FingerprintProjection`, `Keys` to the rest of the system?**
  _25 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.054215625644197074 - nodes in this community are weakly interconnected._
- **Why does `SonaraApp()` connect `Community 8` to `Community 9`, `Community 19`, `Community 21`, `Community 23`, `Community 29`, `Community 33`?**
  _High betweenness centrality (0.002) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.05673274094326726 - nodes in this community are weakly interconnected._
- **Why does `HomeViewModel` connect `Community 2` to `Community 1`, `Community 18`, `Community 31`?**
  _High betweenness centrality (0.002) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.05878332194121668 - nodes in this community are weakly interconnected._