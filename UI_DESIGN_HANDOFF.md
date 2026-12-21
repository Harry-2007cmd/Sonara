# Sonara — UI Redesign Feature Handoff

This document describes the **features and screens that exist in Sonara today**. It is intended for a designer who will improve the visual design and interaction design without removing functionality.

---

## 1. Product context

Sonara is an **offline-first, private music player** for Android.

Key rules:

- No account, login, backend, internet, streaming, or downloads.
- Music is imported from a **local folder** chosen through the Android folder picker.
- Files are indexed **in place** and are never copied into the app.
- Recommendations and style detection happen **on the device**.
- Phone-first, portrait layout.
- Material 3 is the current UI baseline.
- Supports light theme, dark theme, and Android 12+ wallpaper-based dynamic color.
- Minimum Android version: **Android 8.0 / API 26**.

The current brand palette uses a violet/purple primary color with a teal secondary accent.

---

## 2. Global app shell

### Top app bar

- Shows the app title: **Sonara**.
- Contains a **Search** icon that opens the dedicated Search screen.
- Hidden when the full-screen Now Playing player is open.

### Bottom navigation

Four fixed tabs:

1. **Home**
2. **Library**
3. **Playlists**
4. **Settings**

Search is not a bottom tab; it is opened from the top bar.

### Mini player

Appears above the bottom navigation whenever a song is active.

Contains:

- Album art or fallback music-note artwork.
- Song title.
- Artist.
- Thin progress bar showing playback position.
- Play/pause button.
- Next button.

Tapping the whole mini player opens the full Now Playing screen.

### Feedback

- Snackbar messages confirm actions such as “Folder added. Scanning your library…” or “Rescan started”.
- Playback errors can show a snackbar with a **Re-import** action that navigates to Settings.

---

## 3. Screens

## 3.1 Home

**Purpose:** give the user quick access to playback, recently played music, and local recommendations.

### Sections

#### Greeting + Shuffle

- Heading: “Good to hear you”.
- Subtitle: “Your offline library, ready to play.”
- Large **Shuffle all** button that starts shuffled playback of the whole library.

#### Made for you card

- Explains that ranking happens on-device and nothing is uploaded.
- Horizontal chips such as **“Because you like Rock”**.
- Tapping a style chip plays songs of that style.

#### Recommended for you

- Shows up to four recommended songs.
- Header includes **Add all**, which adds the whole recommendation set to the queue.
- Each song row can be played or opened in its action menu.

#### Because you played X

- Appears after listening history exists.
- Uses a completed song as the seed.
- Shows related songs from the same style.
- Includes **Add all [style] to queue**.

#### Next up

- Suggests songs not already in the current queue.
- Includes **Add all**.
- Useful for extending a listening session.

#### Recently played

- Shows the last 12 played songs.
- If no history exists but music is imported, shows: “Play a song and it will show up here.”
- If the library is empty, shows a first-run empty state with **Import music folder**.

### States to design

- Empty library.
- Library present but no listening history.
- AI disabled: no history-based sections, but cold-start suggestions can still appear.
- Recommendations available.
- Suggested songs already in the queue.

---

## 3.2 Library

**Purpose:** browse the full local collection.

### Top controls

- Search field: “Search songs, artists, albums”.
- Tabs:
  - **Songs**
  - **Artists**
  - **Albums**
  - **Genres & Styles**
  - **Folders**

### Songs tab

Sort chips:

- **Title**
- **Artist**
- **Recently added**

Song rows show:

- Artwork or fallback icon.
- Title.
- Artist and album.
- Duration.
- Overflow menu.

Unplayable files are dimmed.

### Group tabs

Artists, Albums, Genres & Styles, and Folders display cards with:

- Artwork or fallback artwork.
- Group name.
- Song count.

Tapping a group opens a detail list of songs in that group.

**Genres & Styles** is unified:

- Tagged genre is preferred.
- On-device classifier labels fill in missing genre tags.
- The user sees one tab instead of separate Genre and Style tabs.

### Multi-select

- Long-press a song to enter selection mode.
- Selected rows are highlighted.
- Selection bar shows the count and actions:
  - **Play next**
  - **Add to queue**
  - **Add to playlist**
  - **Clear**

### Empty states

- “Your library is empty” with **Import music folder**.
- “No matches” for library search.
- “Nothing here yet” for empty group tabs.

---

## 3.3 Search

**Purpose:** quick global lookup across the library.

### Features

- Dedicated search screen opened from the top bar.
- Search field: “Search your library”.
- Searches by **song title, artist, and album**.
- Shows result count, for example “12 results”.
- Results use the same song row component with the same overflow actions.

### States

- Initial empty state: “Search your music”.
- No results: “Nothing matched ‘query’.”
- Results list.

---

## 3.4 Playlists

**Purpose:** create and manage user-made collections.

### Playlist list

- Header: “Playlists”.
- **New playlist** floating action button.
- **Save queue as playlist** button, enabled when the queue has songs.
- Playlist cards show:
  - Playlist icon.
  - Name.
  - Song count.
  - Rename button.
  - Delete button.

### Playlist detail

- Playlist name as the screen title.
- Actions:
  - **Play**
  - **Add to queue**
- Song list with a remove icon on each row.
- Empty playlist state: “Playlist is empty”.

### Dialogs

- Create playlist.
- Rename playlist.
- Delete confirmation explaining that songs remain in the library.
- Save current queue as playlist.

---

## 3.5 Now Playing

**Purpose:** focused full-screen playback and queue management.

This screen hides the normal top bar, bottom navigation, and mini player.

### Content

- Top app bar with back arrow and title “Now playing”.
- Large square artwork card with rounded corners.
- Fallback artwork when no album art exists.
- Song title.
- Artist and album shown as “Artist • Album”.
- Seek slider with elapsed and total time.
- Playback controls:
  - Shuffle toggle.
  - Previous.
  - Play/pause.
  - Next.
  - Repeat mode toggle.
- Queue button showing count, for example “Queue (18)”.
- Inline error text if playback fails.

### Queue sheet

Opened from the Queue button.

Contains:

- Title: “Up next”.
- Count: “[number] songs in queue”.
- Current song highlighted.
- Each queue row supports:
  - Move up.
  - Move down.
  - Remove.
- Empty queue state: “Queue is empty.”

> Current move behavior uses up/down icon buttons. A drag handle would be a new interaction, not an existing one.

---

## 3.6 Settings

**Purpose:** manage imported folders, permissions, appearance, and on-device intelligence.

### Library section

- Explanation: music is indexed in place and not copied.
- **Import music folder** button.
- **Rescan library** button.

### Imported folders

- Lists each imported folder.
- Each item shows:
  - Friendly folder name.
  - Full URI/path text.
  - Remove button.
- Empty state: “No folders imported yet.”

### Permissions and appearance

- Notification permission row:
  - On Android 13+, shows whether notification permission is allowed.
  - Button: **Allow** or **Check**.
  - Notification permission is needed for playback controls.
- Dynamic color switch:
  - “Match Sonara to your wallpaper on supported devices.”

### On-device intelligence

- AI recommendations switch:
  - “Learn from your listening history locally and rank suggestions on this device.”
- **Rebuild style tags** button.
- Supporting text:
  - “Styles fill in missing genre tags. Classification and ranking never use the internet.”

### About Sonara

- “Offline-first music player”.
- Privacy copy explaining:
  - Plays music from folders the user chooses.
  - No account.
  - No streaming.
  - Recommendations stay on-device.
  - Library and listening history stay on the device.

---

## 4. Shared components

## 4.1 Song row

Used in Home, Library, Search, Playlists, and group detail screens.

Contains:

- Artwork or fallback icon.
- Title.
- Artist and album.
- Duration.
- Overflow menu.

Overflow actions:

- **Play next**
- **Add to queue**
- **Add to playlist**

Additional behavior:

- Tap plays the song within the visible list.
- Long-press enters multi-select where supported.
- Selected rows use a highlighted container color.
- Unplayable rows are visually dimmed.

## 4.2 Group card

Used for Artists, Albums, Genres & Styles, and Folders.

Contains:

- Representative artwork.
- Group name.
- Song count.
- Tap navigates into the group.

## 4.3 Artwork

- Uses embedded album art when available.
- Falls back to a music-note icon inside a soft surface container.
- Rounded corners.
- Same artwork system appears in song rows, group cards, mini player, and full player.

## 4.4 Empty state

Reusable pattern with:

- Large icon.
- Title.
- Supporting body text.
- Optional primary action button, usually **Import music folder**.

## 4.5 Chips and buttons

- Sort chips in Library.
- Style chips in Home.
- Text buttons for “Add all”.
- Filled button for Shuffle all.
- Filled tonal buttons for empty-state actions.

---

## 5. Data the UI can display

Designers should assume the following concepts exist.

### Song

- Title
- Artist
- Album
- Album artist
- Genre or predicted style
- Year
- Track number
- Duration
- File size
- Date added
- Relative folder path
- Folder name
- Artwork
- Playable/unplayable state

### Group

- Display name
- Song count
- Artwork

Used for artists, albums, genres/styles, and folders.

### Playlist

- Name
- Song count
- Created date

### Player state

- Current song
- Playing/paused
- Position
- Duration
- Queue
- Current queue index
- Shuffle on/off
- Repeat mode
- Error message

### On-device intelligence data

- Style label
- Confidence
- Energy
- Tempo
- Compact local embedding
- Play events: play, skip, complete
- Completion ratio
- Hour of day

Most of this is internal, but it explains how recommendations and style grouping work.

---

## 6. States that need visual design

Please provide visual treatment for these:

1. First launch / no imported folders
2. Importing or scanning in progress
3. Library empty after scan
4. Search with no query
5. Search with no results
6. Artists/albums/genres/folders empty
7. Playlist list empty
8. Playlist detail empty
9. Queue empty
10. No listening history
11. AI recommendations disabled
12. Recommendations available
13. Song currently playing
14. Song selected in multi-select mode
15. Unplayable or broken file
16. Playback error
17. Notification permission not granted
18. Light theme
19. Dark theme
20. Dynamic color enabled

---

## 7. Interaction rules to preserve

- “Play next” and “Add to queue” are different actions and should remain distinct.
- The mini player must remain reachable on all main tabs.
- Now Playing should feel like an immersive overlay, not a normal nested page.
- Every song row should expose the same three actions consistently.
- Add-to-playlist should work from Home, Library, Search, and group detail screens.
- Multi-select is triggered by long-press in Library.
- Recommendations are local and private; privacy reassurance should be visible but not overwhelming.
- Style chips play that style immediately.
- “Add all” adds the whole section to the queue.
- “Next up” should avoid suggesting songs already in the queue.

---

## 8. Redesign opportunities

These are not missing features, but areas where a designer can improve the current UI:

- Stronger visual identity than the current default Material 3 look.
- Better hierarchy between recommendations, recently played, and library browsing.
- More expressive Now Playing screen with artwork-driven color.
- Clearer mini player with a better progress affordance.
- More compact song row for dense libraries.
- Better scanning/indexing status feedback.
- More polished empty and first-run experience.
- Better presentation of privacy/local-AI messaging.
- More intuitive queue reordering.
- Improved tablet/large-screen layouts, if desired.

---

## 9. Source screens

For reference, the current implementation lives under:

```text
app/src/main/java/dev/sonara/player/ui/
├── SonaraApp.kt              # App shell, navigation, mini player
├── home/HomeScreen.kt
├── library/LibraryScreen.kt
├── search/SearchScreen.kt
├── playlists/PlaylistsScreen.kt
├── player/PlayerScreen.kt    # Full player + queue sheet
├── settings/SettingsScreen.kt
├── components/SongComponents.kt
└── theme/                    # Colors, typography, Material 3 theme
```
