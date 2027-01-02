# Sound: EQ + Automatic Loudness Normalization Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a gentle, customizable bass/treble EQ and automatic per-song loudness normalization to Sonara playback, with background loudness analysis and no hi-res output setting.

**Architecture:** One custom Media3 `AudioProcessor` in the player's audio sink chain applies normalization gain, bass/treble shelving biquads, auto headroom and smoothing on 16-bit PCM. Loudness data is tag-first (ReplayGain/R128 tags) with an EBU R128 background scan stored in a new Room table; `SoundSettings` merges DataStore preferences and the loudness table into one flow consumed by `PlaybackService`. A Settings "Sound" section edits the preferences and shows scan progress.

**Tech Stack:** Kotlin, Media3 1.11.1 (ExoPlayer, `AudioProcessor`), Room (v3 migration), DataStore Preferences, WorkManager + Hilt Worker, Jetpack Compose Material 3, JUnit4.

**Spec:** Approved design in the 2026-12-28 session (summarized in Global Constraints and the Tasks below).

## Global Constraints

- No new Gradle dependencies; use existing Media3, Room, DataStore, WorkManager, Compose, JUnit4.
- minSdk 26, targetSdk 37, Kotlin 2.4, JVM 17.
- Playback processor chain runs with `setEnableFloatOutput(false)` — the Media3 pipeline inserts `ToInt16PcmAudioProcessor` before custom processors, so `SonaraDspProcessor` receives `ENCODING_PCM_16BIT` (1–2 channels, any sample rate).
- EQ: low shelf 105 Hz, high shelf 10 kHz, range −6.0…+6.0 dB, 0.5 dB steps, defaults **on**, bass **+2.0 dB**, treble **+1.5 dB**.
- Normalization: **on** by default; ReplayGain 2.0 reference **−18 LUFS**; peak ceiling **−1 dBFS**; R128 tags are relative to −23 LUFS so add +5 dB.
- Gain cap: `effectiveGainDb(gainDb, peakDb) = min(gainDb, −1 − peakDb)`; when `peakDb == null`, `min(gainDb, 0)`.
- Headroom: pre-attenuate by `max(0, bassDb, trebleDb)` dB so EQ boosts never clip.
- Smoothing: gain ramps and filter crossfades over 20 ms.
- Background scan: WorkManager unique work `sonara_loudness`, constraints charging + battery not low, `ExistingWorkPolicy.KEEP`, results saved per song.
- Automatic: enabled by default with no first-run write (defaults live in `AppPrefs`).
- No hi-res setting, no presets, no album gain, no manual scan button, no network.
- Reference apps (PixelPlayer, AuraPlay, etc., GPL-3.0) are design references only — all code is written from the standards.
- Commit after each task on a feature branch `feature/sound-eq-normalization` (create from `main` first).

## Review Focus

1. Sample rates other than 48 kHz (44.1 kHz MP3/FLAC): K-weighting coefficients must be derived from the actual rate; 1 kHz tone at −23 dBFS stereo must read −23.0 ±0.3 LUFS at both 48 k and 44.1 k.
2. Mono files and mono output devices (`channelCount == 1`): processor interleaving and meter channel counting must handle 1 channel without reading/writing past frame bounds.
3. Silence, very short tracks (<400 ms), and undecodable files: analysis returns null, row is stored as `unavailable` with 0 dB, worker moves on and never loops forever; no NaN gain.
4. Malformed or partial tags (e.g. `"-6.5 dB"`, `"+2.0"`, bad numbers, R128 only, missing peak): bad values are ignored, R128-only gain is capped at 0 dB because peak is unknown, untagged files fall through to analysis.
5. Track change / seek / live slider change mid-ramp: no click (gain ramps, filters crossfade), filter state resets on flush, and a track with no loudness row plays at 0 dB gain (never inherits the previous song's gain).
6. 16-bit input/output round trip: unity settings reproduce samples exactly; full-scale input never wraps around on integer conversion (clamp to −32768…32767).

---

### Task 1: EQ biquad filters

**Files:**
- Create: `app/src/main/java/dev/sonara/player/audio/Biquad.kt`
- Test: `app/src/test/java/dev/sonara/player/audio/BiquadTest.kt`

**Interfaces:**
- Consumes: Kotlin stdlib `kotlin.math`.
- Produces:
  ```kotlin
  package dev.sonara.player.audio
  class Biquad {
      fun setLowShelf(sampleRateHz: Int, freqHz: Float, gainDb: Float)
      fun setHighShelf(sampleRateHz: Int, freqHz: Float, gainDb: Float)
      fun setIdentity()
      fun setCoefficients(b0: Float, b1: Float, b2: Float, a1: Float, a2: Float) // a0 already normalized to 1
      fun reset()
      fun process(channel: Int, input: Float): Float // channel 0 or 1
  }
  ```
  Transposed Direct Form II with per-channel state (`z1`, `z2` as `FloatArray(2)`). RBJ cookbook shelf formulas with shelf slope S = 1 (`alpha = sin(w0)/2 * sqrt(2)`), coefficients divided by `a0`. `setIdentity()` sets `b0=1, b1=b2=a1=a2=0`; `reset()` zeroes state only.

- [ ] **Step 1: Create branch and write the failing test**

```bash
git checkout -b feature/sound-eq-normalization
```

`BiquadTest.kt` — helper `gainDbAt(biquad, freqHz, sampleRate)`: feed a sine of amplitude 0.25 for 1 s (after settling 0.5 s), measure output RMS over the last 0.25 s, return `20*log10(outRms / inRms)`. Tests:

```kotlin
@Test fun `low shelf boosts lows and leaves highs alone`() {
    // low shelf 48000 Hz, 105 Hz, +6 dB
    assertTrue(abs(gainDbAt(low, 30.0) - 6.0) < 0.5)
    assertTrue(abs(gainDbAt(low, 5000.0)) < 0.2)
}
@Test fun `high shelf boosts highs and leaves lows alone`() {
    // high shelf 48000 Hz, 10000 Hz, +6 dB
    assertTrue(abs(gainDbAt(high, 200.0)) < 0.2)
    assertTrue(abs(gainDbAt(high, 18000.0) - 6.0) < 0.8)
}
@Test fun `identity passes every sample unchanged`() {
    // setIdentity(); process a range of values incl. 0f, 0.5f, -0.5f, 1f, -1f -> assertEquals(input, output, 0f)
}
@Test fun `zero gain shelf is unity`() {
    // low shelf +0 dB: 30 Hz and 5000 Hz gains within 0.01 dB, and output equals input within 1e-5
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "dev.sonara.player.audio.BiquadTest" --console=plain`
Expected: FAIL — unresolved reference `Biquad`.

- [ ] **Step 3: Implement `Biquad`** in `audio/Biquad.kt` per the interface above. Store channel states separately and process channel index independently.

- [ ] **Step 4: Run test to verify it passes**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "dev.sonara.player.audio.BiquadTest" --console=plain`
Expected: PASS (4 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/sonara/player/audio/Biquad.kt app/src/test/java/dev/sonara/player/audio/BiquadTest.kt
git commit -m "add shelf biquad filters for bass and treble EQ"
```

---

### Task 2: EBU R128 loudness meter and gain policy

**Files:**
- Create: `app/src/main/java/dev/sonara/player/audio/EbuR128.kt`
- Test: `app/src/test/java/dev/sonara/player/audio/EbuR128Test.kt`

**Interfaces:**
- Consumes: `Biquad` from Task 1.
- Produces:
  ```kotlin
  package dev.sonara.player.audio
  data class TrackLoudness(val gainDb: Float, val peakDb: Float?)
  object EbuR128 {
      const val TARGET_LUFS = -18f
      const val PEAK_CEILING_DB = -1f
      fun analysisGainDb(integratedLufs: Float): Float          // TARGET_LUFS - integratedLufs
      fun effectiveGainDb(gainDb: Float, peakDb: Float?): Float // see Global Constraints
      class Meter(sampleRateHz: Int, channels: Int) {          // channels 1 or 2
          fun add(interleaved: FloatArray, frameCount: Int)     // raw (unweighted) float samples, -1..1
          fun integratedLufs(): Float?                          // null if no gated blocks / silence
          fun peakDb(): Float                                   // sample peak, floor -120 dB
      }
  }
  ```

Implementation values (non-negotiable):
- K-weighting stage 1 (high shelf) at any sample rate `fs`: `K = tan(PI * 1681.974450955533 / fs)`, `G = 3.999843853973347` dB, `Q = 0.7071752369554196`, `Vh = 10^(G/20)`, `Vb = Vh^0.4996667741545416`, `a0 = 1 + K/Q + K*K`;
  `b0 = (Vh + Vb*K/Q + K*K)/a0`, `b1 = 2*(K*K - Vh)/a0`, `b2 = (Vh - Vb*K/Q + K*K)/a0`, `a1 = 2*(K*K - 1)/a0`, `a2 = (1 - K/Q + K*K)/a0`.
- K-weighting stage 2 (high-pass): `f0 = 38.13547087602444`, `Q = 0.5003270373238773`, `K = tan(PI * f0 / fs)`, `a0 = 1 + K/Q + K*K`; `b0 = K*K/a0`, `b1 = -2*K*K/a0`, `b2 = K*K/a0`, `a1 = 2*(K*K - 1)/a0`, `a2 = (1 - K/Q + K*K)/a0`.
- Load coefficients with `Biquad.setCoefficients`.
- Blocks: 100 ms hops (`hopFrames = fs / 10`), 400 ms window = sum of last 4 completed hops; blocks appear from the 4th hop onward (75% overlap). Per block, energy `E = sum over channels of meanSquare(weighted, window)` where each channel has weight 1.0. Incomplete trailing hops are dropped.
- Gating: absolute gate loudness −70.0 LUFS (block passes if `-0.691 + 10*log10(E) > -70`); relative gate = (mean E of abs-passing blocks) → `Lrel = -0.691 + 10*log10(meanE) - 10`; final mean E over blocks passing both gates. `integratedLufs() = (-0.691 + 10*log10(meanE)).toFloat()` or null if no blocks pass. Peak is max `abs(raw sample)` over all added frames before weighting; `peakDb() = 20*log10(max(maxPeak, 1e-6))`.

- [ ] **Step 1: Write the failing tests** in `EbuR128Test.kt` (helper `tone(amplitude, freqHz, seconds, sampleRate, channels)` returns interleaved `FloatArray` of a sine; feed in chunks, e.g. 1024 frames):

```kotlin
@Test fun `stereo 1 kHz at minus 23 dBFS reads minus 23 LUFS at 48 kHz`() {
    // amplitude 0.1, 2 s, 48000 Hz, 2 channels
    assertEquals(-23.0f, meter.integratedLufs()!!, 0.3f)
    assertEquals(-20.0f, meter.peakDb(), 0.05f)
}
@Test fun `stereo minus 23 dBFS reads same at 44 point 1 kHz`() {
    // same at 44100 Hz: assertEquals(-23.0f, ..., 0.3f)
}
@Test fun `mono 1 kHz at amplitude 0_1 reads 3 dB lower than stereo`() {
    // 48000 Hz, 1 channel, 0.1, 2 s: assertEquals(-26.0f, ..., 0.3f)
}
@Test fun `silence and short clips return null`() {
    // zeros for 2 s -> integratedLufs() == null; 1 kHz for 200 ms -> null; 1 s tone -> non-null
}
@Test fun `relative gate excludes quiet passages`() {
    // 2 s amplitude 0.1 followed by 2 s amplitude 0.001, stereo 48000:
    // assertEquals(-23.0f, integratedLufs()!!, 0.4f)
}
@Test fun `gain policy applies target and peak ceiling`() {
    assertEquals(5.0f, EbuR128.analysisGainDb(-23f), 0.001f)
    assertEquals(5.0f, EbuR128.effectiveGainDb(5f, -6f), 0.001f)
    assertEquals(5.0f, EbuR128.effectiveGainDb(10f, -6f), 0.001f)   // capped by -1 - (-6)
    assertEquals(0f, EbuR128.effectiveGainDb(8f, null), 0.001f)    // unknown peak: attenuate only
    assertEquals(-4f, EbuR128.effectiveGainDb(-4f, -1f), 0.001f)
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "dev.sonara.player.audio.EbuR128Test" --console=plain`
Expected: FAIL — unresolved reference `EbuR128`.

- [ ] **Step 3: Implement `EbuR128.kt`** per the formulas and block/gating rules above.

- [ ] **Step 4: Run tests to verify they pass**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "dev.sonara.player.audio.EbuR128Test" --console=plain`
Expected: PASS (6 tests). If the 1 kHz calibration is off by a fixed constant, adjust the coefficient scaling only — do not change the −23.0 expected values.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/sonara/player/audio/EbuR128.kt app/src/test/java/dev/sonara/player/audio/EbuR128Test.kt
git commit -m "add EBU R128 loudness meter and gain policy"
```

---

### Task 3: DSP core (gain ramp, EQ crossfade, headroom)

**Files:**
- Create: `app/src/main/java/dev/sonara/player/audio/DspCore.kt`
- Test: `app/src/test/java/dev/sonara/player/audio/DspCoreTest.kt`

**Interfaces:**
- Consumes: `Biquad` (Task 1), `EbuR128.effectiveGainDb` (Task 2).
- Produces:
  ```kotlin
  package dev.sonara.player.audio
  class DspCore {
      data class Params(
          val eqEnabled: Boolean = true,
          val bassDb: Float = 2f,
          val trebleDb: Float = 1.5f,
          val normalizationEnabled: Boolean = true,
          val trackGainDb: Float = 0f,
          val trackPeakDb: Float? = null,
      )
      fun configure(sampleRateHz: Int, channelCount: Int) // channelCount 1 or 2; resets state
      fun setParams(params: Params)                      // safe to call from any thread (@Volatile)
      fun process(input: ShortArray, output: ShortArray, frameCount: Int) // interleaved, input.size >= frameCount*channels
      fun reset()                                        // zero filter state, snap gain, cancel fades
  }
  ```
  Constants: bass shelf 105 Hz, treble shelf 10 kHz, ramp 20 ms (`rampFrames = sampleRateHz * 20 / 1000`), EQ slider gains clamped to −6f…+6f, dB→linear via `10^(db/20)`.

  Behaviour:
  - `process` reads requested params once at buffer start. First buffer after `configure`/`reset` snaps instantly to requested params (no ramp/fade). Later param changes: ramp gain linearly in amplitude over `rampFrames`; if effective shelf gains changed (where `eqBass = if (eqEnabled) bassDb.coerceIn(-6f, 6f) else 0f`), move old filters to fade path (keeping their state), create new active filters with zero state, and crossfade old→new linearly over `rampFrames` frames. When a new change arrives mid-fade, drop the old fade path and start again from the current active filters.
  - Per frame: `gainStep` applies to `currentGain` once; per channel: `x = short / 32768f`, `x *= currentGain`, active path = treble(active) ∘ bass(active), fade path = treble(fade) ∘ bass(fade), blend by fade progress; output `= (y * 32768f).roundToInt().coerceIn(-32768, 32767)`.
  - `targetGain = normGain * headroom`: `normGain = if (normalizationEnabled) 10^(EbuR128.effectiveGainDb(trackGainDb, trackPeakDb)/20) else 1f`; `headroom = 10^(-max(0f, eqBass, eqTreble)/20)`.

- [ ] **Step 1: Write the failing tests** in `DspCoreTest.kt`:

```kotlin
@Test fun `unity settings pass 16-bit samples through unchanged`() {
    // configure(48000, 2); setParams(Params(eqEnabled=false, normalizationEnabled=false))
    // process [1000,-1000, 20000,-20000, 32767,-32768] frameCount=3 -> exact equal output
}
@Test fun `normalization applies capped gain after ramp`() {
    // configure(48000, 1); setParams(Params(eqEnabled=false, normalizationEnabled=true, trackGainDb=10f, trackPeakDb=-6f))
    // effective = 5 dB -> 1.778x. Feed 4096 constant for 1920 frames in two 960-frame buffers.
    // Average of last 480 output samples == 4096 * 1.778 within 40
}
@Test fun `bass boost with headroom stays inside full scale`() {
    // configure(48000, 1); setParams(Params(eqEnabled=true, bassDb=6f, trebleDb=0f, normalizationEnabled=false))
    // 50 Hz sine amplitude 0.9 for 2 s -> peak output between 26000 and 31130 (boost applied; no clipping)
}
@Test fun `gain change ramps smoothly`() {
    // configure(48000, 1); unity params; feed constant 8192 -> last output ~8192
    // setParams(Params(eqEnabled=false, normalizationEnabled=true, trackGainDb=-6f))
    // first sample after change differs from previous output by < 20; after 960 frames output within 30 of 8192*0.5012
}
@Test fun `reset snaps gain without ramp`() {
    // after a gain change, call reset() -> first output is already at new target (within rounding)
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "dev.sonara.player.audio.DspCoreTest" --console=plain`
Expected: FAIL — unresolved reference `DspCore`.

- [ ] **Step 3: Implement `DspCore.kt`** per the behaviour above.

- [ ] **Step 4: Run tests to verify they pass**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "dev.sonara.player.audio.DspCoreTest" --console=plain`
Expected: PASS (5 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/sonara/player/audio/DspCore.kt app/src/test/java/dev/sonara/player/audio/DspCoreTest.kt
git commit -m "add DSP core with gain ramp, EQ crossfade and auto headroom"
```

---

### Task 4: ReplayGain / R128 tag parser

**Files:**
- Create: `app/src/main/java/dev/sonara/player/data/loudness/ReplayGainTags.kt`
- Test: `app/src/test/java/dev/sonara/player/data/loudness/ReplayGainTagsTest.kt`

**Interfaces:**
- Consumes: `TrackLoudness` and `EbuR128.TARGET_LUFS` (Task 2).
- Produces:
  ```kotlin
  package dev.sonara.player.data.loudness
  object ReplayGainTags {
      fun parseId3Txxx(tag: ByteArray): Map<String, String>       // full ID3v2 tag incl. 10-byte header; keys uppercased
      fun parseVorbisComments(block: ByteArray): Map<String, String> // vendor len/string + count + [len/string]; keys uppercased
      fun gainFrom(tags: Map<String, String>): TrackLoudness?    // null when no usable loudness tag
  }
  ```
  Rules:
  - Tag keys: `REPLAYGAIN_TRACK_GAIN`, `REPLAYGAIN_TRACK_PEAK`, `R128_TRACK_GAIN` (lookup case-insensitive).
  - Prefer ReplayGain when its gain parses; otherwise R128.
  - Gain string parse: trim, strip trailing `dB` (case-insensitive, trimmed), `toFloatOrNull`, require finite. R128 value is Q7.8 relative to −23 LUFS: `gainDb = value/256f + (TARGET_LUFS + 23f)` (= +5 dB).
  - Peak (only ReplayGain): linear `toFloatOrNull`, require finite and `> 0`; `peakDb = 20*log10(peak)`; invalid/missing → null.
  - ID3: only major versions 3 and 4; frame size synchsafe for v4, big-endian for v3; stop on zero/invalid id or out-of-bounds frame. TXXX body: encoding byte (0 ISO-8859-1, 1 UTF-16 with BOM else UTF-16BE, 2 UTF-16BE, 3 UTF-8), description terminated (single 0 byte, or 2-byte 0 for UTF-16) then value; decode both; skip empty description/value. Other frames skipped.
  - Vorbis comment: little-endian lengths/count; each comment `KEY=VALUE`; ignore malformed entries; return empty map when out of bounds (do not throw).

- [ ] **Step 1: Write the failing tests** in `ReplayGainTagsTest.kt` (build bytes with helpers in the test — no Android classes):

```kotlin
@Test fun `parses ID3v2_3 TXXX gain and peak`() {
    // ID3 header v3 + one TXXX frame, encoding 0, "REPLAYGAIN_TRACK_GAIN\0-6.50 dB" + TXXX "REPLAYGAIN_TRACK_PEAK\00.500000"
    // gainFrom -> gainDb == -6.5 (0.001), peakDb == -6.02 (0.02)
}
@Test fun `parses Vorbis comments and prefers ReplayGain over R128`() {
    // comments: replaygain_track_gain=+2.25 dB, r128_track_gain=256 -> gainDb == 2.25
}
@Test fun `R128 only converts from minus 23 to minus 18 reference`() {
    // r128_track_gain=256 -> gainDb == 6.0 (0.001), peakDb == null
    // EbuR128.effectiveGainDb(6.0f, null) == 0f
}
@Test fun `malformed or absent tags yield null and never throw`() {
    // gain "- dB" only -> null; non-ID3 bytes -> emptyMap; truncated TXXX frame -> no crash;
    // Vorbis block with truncated length -> emptyMap; unknown keys only -> null
}
@Test fun `skips other ID3 frames before TXXX`() {
    // TIT2 frame then TXXX frame in v4 (synchsafe sizes) -> gain parsed
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "dev.sonara.player.data.loudness.ReplayGainTagsTest" --console=plain`
Expected: FAIL — unresolved reference `ReplayGainTags`.

- [ ] **Step 3: Implement `ReplayGainTags.kt`** per the rules above.

- [ ] **Step 4: Run tests to verify they pass**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "dev.sonara.player.data.loudness.ReplayGainTagsTest" --console=plain`
Expected: PASS (5 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/sonara/player/data/loudness/ReplayGainTags.kt app/src/test/java/dev/sonara/player/data/loudness/ReplayGainTagsTest.kt
git commit -m "add ReplayGain and R128 tag parsing"
```

---

### Task 5: Database, preferences and SoundSettings state

**Files:**
- Modify: `app/src/main/java/dev/sonara/player/data/db/Entities.kt`
- Modify: `app/src/main/java/dev/sonara/player/data/db/Daos.kt`
- Modify: `app/src/main/java/dev/sonara/player/data/db/SonaraDatabase.kt`
- Modify: `app/src/main/java/dev/sonara/player/di/AppModule.kt`
- Modify: `app/src/main/java/dev/sonara/player/data/repository/DefaultMusicRepository.kt`
- Modify: `app/src/main/java/dev/sonara/player/data/prefs/AppPreferences.kt`
- Create: `app/src/main/java/dev/sonara/player/playback/SoundSettings.kt`

**Interfaces:**
- Consumes: `AppPreferences`, `SonaraDatabase`, `TrackLoudness`, `EbuR128.TARGET_LUFS`.
- Produces:
  - `Entities.kt`:
    ```kotlin
    @Entity(tableName = "track_loudness")
    data class TrackLoudnessEntity(
        @PrimaryKey val songId: Long,
        val gainDb: Float,
        val peakDb: Float?,
        val source: String,   // "tag" | "analysis" | "unavailable"
        val updatedAt: Long,
    ) { companion object { const val SOURCE_TAG = "tag"; const val SOURCE_ANALYSIS = "analysis"; const val SOURCE_UNAVAILABLE = "unavailable" } }

    data class MissingLoudness(val songId: Long, val uri: String)
    ```
  - `Daos.kt` — `@Dao interface LoudnessDao`:
    ```kotlin
    @Query("SELECT * FROM track_loudness") fun observeAll(): Flow<List<TrackLoudnessEntity>>
    @Query("SELECT s.id AS songId, s.uri AS uri FROM songs s LEFT JOIN track_loudness l ON l.songId = s.id WHERE l.songId IS NULL AND s.isPlayable = 1 AND s.isHidden = 0 ORDER BY s.id ASC LIMIT :limit")
    suspend fun songsMissing(limit: Int): List<MissingLoudness>
    @Upsert suspend fun upsert(row: TrackLoudnessEntity)
    @Query("DELETE FROM track_loudness WHERE songId IN (:songIds)") suspend fun deleteBySongIds(songIds: List<Long>)
    @Query("SELECT COUNT(*) FROM track_loudness l JOIN songs s ON s.id = l.songId WHERE s.isHidden = 0 AND s.isPlayable = 1 AND l.source != 'unavailable'")
    fun observeMeasuredCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM songs WHERE isHidden = 0 AND isPlayable = 1") fun observePlayableCount(): Flow<Int>
    ```
  - `SonaraDatabase`: version 3, add `TrackLoudnessEntity::class`, `abstract fun loudnessDao(): LoudnessDao`, and
    ```kotlin
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `track_loudness` (`songId` INTEGER NOT NULL, `gainDb` REAL NOT NULL, `peakDb` REAL, `source` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`songId`))")
        }
    }
    ```
  - `AppModule.provideDatabase`: `.addMigrations(SonaraDatabase.MIGRATION_1_2, SonaraDatabase.MIGRATION_2_3)`.
  - `DefaultMusicRepository.deleteSongsPermanently`: add `loudnessDao.deleteBySongIds(chunk)` next to the other child deletes; store `private val loudnessDao = database.loudnessDao()`.
  - `AppPreferences` / `AppPrefs`: add
    ```kotlin
    val eqEnabled: Boolean = true,
    val bassGainDb: Float = 2f,
    val trebleGainDb: Float = 1.5f,
    val normalizationEnabled: Boolean = true,
    ```
    with keys `eq_enabled`, `bass_gain_db`, `treble_gain_db`, `normalization_enabled` (boolean/float Preferences keys, defaults as above), and suspend setters `setEqEnabled`, `setBassGainDb` (coerceIn −6f..6f), `setTrebleGainDb` (coerceIn −6f..6f), `setNormalizationEnabled`.
  - `playback/SoundSettings.kt`:
    ```kotlin
    data class SoundState(
        val eqEnabled: Boolean = true,
        val bassDb: Float = 2f,
        val trebleDb: Float = 1.5f,
        val normalizationEnabled: Boolean = true,
        val gains: Map<Long, TrackLoudness> = emptyMap(),
    )
    @Singleton
    class SoundSettings @Inject constructor(preferences: AppPreferences, database: SonaraDatabase) {
        val state: StateFlow<SoundState> // combine(preferences.prefs, database.loudnessDao().observeAll()) mapped, stateIn(scope, Eagerly, SoundState())
    }
    ```
    The flow maps each `TrackLoudnessEntity` to `TrackLoudness(gainDb, peakDb)` keyed by `songId`. Use own `CoroutineScope(SupervisorJob() + Dispatchers.Default)` in the singleton.

- [ ] **Step 1: Add entity, projection, DAO, database v3 + migration, module registration, repository cleanup.**
- [ ] **Step 2: Extend `AppPreferences` / `AppPrefs` with the sound keys and setters.**
- [ ] **Step 3: Create `SoundSettings` / `SoundState`.**
- [ ] **Step 4: Verify compilation**

Run: `.\gradlew.bat :app:compileDebugKotlin --console=plain`
Expected: BUILD SUCCESSFUL (Room KSP validates schema/migration fields).

- [ ] **Step 5: Run existing unit tests to check nothing broke**

Run: `.\gradlew.bat :app:testDebugUnitTest --console=plain`
Expected: BUILD SUCCESSFUL, all existing tests pass.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/dev/sonara/player/data/db app/src/main/java/dev/sonara/player/di/AppModule.kt app/src/main/java/dev/sonara/player/data/repository/DefaultMusicRepository.kt app/src/main/java/dev/sonara/player/data/prefs/AppPreferences.kt app/src/main/java/dev/sonara/player/playback/SoundSettings.kt
git commit -m "add loudness storage, sound preferences and SoundSettings state"
```

---

### Task 6: Tag reader, decoder analyzer, background worker and scheduling

**Files:**
- Create: `app/src/main/java/dev/sonara/player/data/loudness/LoudnessTagReader.kt`
- Create: `app/src/main/java/dev/sonara/player/data/loudness/LoudnessAnalyzer.kt`
- Create: `app/src/main/java/dev/sonara/player/work/LoudnessWorker.kt`
- Modify: `app/src/main/java/dev/sonara/player/work/IndexWorker.kt`
- Modify: `app/src/main/java/dev/sonara/player/MainActivity.kt`

**Interfaces:**
- Consumes: `ReplayGainTags` (Task 4), `EbuR128.Meter`, `EbuR128.analysisGainDb` (Task 2), `LoudnessDao`, `TrackLoudnessEntity`, `MissingLoudness` (Task 5).
- Produces:
  - `LoudnessTagReader`:
    ```kotlin
    class LoudnessTagReader @Inject constructor(@ApplicationContext private val context: Context) {
        suspend fun read(documentUri: String): TrackLoudness? // Dispatchers.IO; null when no usable tags
    }
    ```
    Opens `contentResolver.openInputStream(uri)`. If the first bytes are `ID3`: read header, synchsafe size, then the whole tag (cap 4 MB) and call `ReplayGainTags.parseId3Txxx` → `gainFrom`. If `fLaC`: parse 4-byte metadata block headers (type = byte & 0x7F, length = 24-bit BE, last flag = byte & 0x80); for type 4 read the block and call `parseVorbisComments` → `gainFrom`; otherwise skip exactly; stop at last block; cap total metadata at 8 MB. Other file types → null.
  - `LoudnessAnalyzer`:
    ```kotlin
    class LoudnessAnalyzer @Inject constructor(@ApplicationContext private val context: Context) {
        data class Measurement(val integratedLufs: Float, val peakDb: Float)
        suspend fun analyze(documentUri: String): Measurement? // Dispatchers.Default; null when undecodable/too short/silent
    }
    ```
    Synchronous `MediaExtractor` + `MediaCodec` decode: select first audio track; `MediaCodec.createDecoderByType(mime)`, configure with the track format, start; feed input from extractor (`readSampleData`; queue EOS with size 0 at end of stream); drain output; on `INFO_OUTPUT_FORMAT_CHANGED` read `KEY_SAMPLE_RATE`, `KEY_CHANNEL_COUNT`, and `KEY_PCM_ENCODING` (default `ENCODING_PCM_16BIT`), create `EbuR128.Meter(sampleRate, min(channelCount, 2))`. Convert output buffers (16-bit LE or float) to interleaved FloatArray for the first min(channelCount, 2) channels (stride by full channelCount when > 2), scale 16-bit by `/32768f`. Call `meter.add(floats, frames)`. Break on output buffer `BUFFER_FLAG_END_OF_STREAM`. Release codec and extractor in `finally`. Return `Measurement(lufs, meter.peakDb())` when `meter.integratedLufs()` is non-null. Use a cancellation-free bounded loop (timeout 10_000 µs on dequeue) so undecodable files terminate.
  - `LoudnessWorker`:
    ```kotlin
    @HiltWorker
    class LoudnessWorker @AssistedInject constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val loudnessDao: LoudnessDao,
        private val tagReader: LoudnessTagReader,
        private val analyzer: LoudnessAnalyzer,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result
        companion object {
            const val WORK_NAME = "sonara_loudness"
            fun request(): OneTimeWorkRequest // Constraints: setRequiresCharging(true), setRequiresBatteryNotLow(true)
            fun enqueue(context: Context)     // enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request())
        }
    }
    ```
    `doWork`: loop while `!isStopped`: fetch `loudnessDao.songsMissing(25)`; empty → `Result.success()`; for each song: if `isStopped` return `Result.retry()`; measure: tag read (exceptions ignored) → row `SOURCE_TAG`; else analyzer → row `SOURCE_ANALYSIS` with `gainDb = EbuR128.analysisGainDb(lufs)`; null or any throwable → row `(gainDb = 0f, peakDb = null, source = SOURCE_UNAVAILABLE)`. Upsert each row immediately. After loop return `Result.retry()`.
  - `IndexWorker.doWork`: on success, call `LoudnessWorker.enqueue(applicationContext)` before returning.
  - `MainActivity.onCreate`: call `LoudnessWorker.enqueue(this)` (after `super.onCreate`).

- [ ] **Step 1: Implement `LoudnessTagReader`** (uses Task 4 parser).
- [ ] **Step 2: Implement `LoudnessAnalyzer`** (uses Task 2 meter).
- [ ] **Step 3: Implement `LoudnessWorker`** with companion scheduler; call `enqueue` from `IndexWorker` and `MainActivity`.
- [ ] **Step 4: Verify compilation**

Run: `.\gradlew.bat :app:compileDebugKotlin --console=plain`
Expected: BUILD SUCCESSFUL (Hilt generates the worker).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/sonara/player/data/loudness/LoudnessTagReader.kt app/src/main/java/dev/sonara/player/data/loudness/LoudnessAnalyzer.kt app/src/main/java/dev/sonara/player/work/LoudnessWorker.kt app/src/main/java/dev/sonara/player/work/IndexWorker.kt app/src/main/java/dev/sonara/player/MainActivity.kt
git commit -m "add background loudness analysis worker and scheduling"
```

---

### Task 7: Media3 processor wrapper and playback wiring

**Files:**
- Create: `app/src/main/java/dev/sonara/player/audio/SonaraDspProcessor.kt`
- Modify: `app/src/main/java/dev/sonara/player/playback/PlaybackService.kt`

**Interfaces:**
- Consumes: `DspCore` (Task 3), `SoundSettings` / `SoundState` (Task 5).
- Produces:
  - `SonaraDspProcessor` (`@UnstableApi`, extends `androidx.media3.common.audio.BaseAudioProcessor`):
    ```kotlin
    @UnstableApi
    class SonaraDspProcessor : BaseAudioProcessor() {
        private val core = DspCore()
        @Volatile private var requested = DspCore.Params()
        fun setParams(params: DspCore.Params)
        override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat
        override fun queueInput(inputBuffer: ByteBuffer)
        override fun onFlush() // core.reset()
        override fun onReset()  // nothing
        override fun onQueueEndOfStream() // nothing
    }
    ```
    `onConfigure`: if `encoding != C.ENCODING_PCM_16BIT` or `channelCount !in 1..2` return `AudioProcessor.AudioFormat.NOT_SET` (processor inactive, pipeline bypasses it); else `core.configure(sampleRate, channelCount)` and return `inputAudioFormat`.
    `queueInput`: frameCount = `remaining / (2 * channels)`; if 0 return; read little-endian shorts from the ByteBuffer (order `ByteOrder.LITTLE_ENDIAN`; copy via `asShortBuffer`, advancing `inputBuffer.position` by consumed bytes); `core.setParams(requested)`; `core.process(inShorts, outShorts, frameCount)`; `val out = replaceOutputBuffer(outShorts.size * 2)`; write outShorts little-endian; `out.position(outShorts.size * 2)` (BaseAudioProcessor expects the returned buffer flipped/positioned at end? Use `out.order(ByteOrder.LITTLE_ENDIAN)`; after writing via `asShortBuffer().put(outShorts)`, set `out.position(outShorts.size * 2)` so remaining() == 0? Check ToInt16PcmAudioProcessor: it writes bytes then calls `buffer.position(size)` — no flip; BaseAudioProcessor.getOutput reads `buffer.flip()`? Inspect `replaceOutputBuffer`/`getOutput` in BaseAudioProcessor: it sets `outputBuffer = buffer` then... implementer should mirror ToInt16PcmAudioProcessor: it ends with `outputBuffer.position(resampledSize)`? Verify against the Media3 source before finishing. Mirror `ChannelMappingAudioProcessor`/`ToInt16PcmAudioProcessor` pattern: `ByteBuffer buffer = replaceOutputBuffer(size); ...; buffer.position(size);` No flip.
  - `PlaybackService`:
    - `@Inject lateinit var soundSettings: SoundSettings`
    - `private val dspProcessor = SonaraDspProcessor()`
    - `private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)` (cancel in `onDestroy`)
    - Player built with a private `ProcessorRenderersFactory(this, dspProcessor)` extending `DefaultRenderersFactory(context)` overriding
      ```kotlin
      override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean): AudioSink =
          DefaultAudioSink.Builder(context)
              .setEnableFloatOutput(false)
              .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
              .setAudioProcessors(arrayOf(processor))
              .build()
      ```
    - Player listener (`player.addListener(...)`) calls `pushParams()` on `onMediaItemTransition`, `onTimelineChanged`, `onPlaybackStateChanged`.
    - `scope.launch { soundSettings.state.collect { pushParams() } }` started in `onCreate` after player creation.
    - `pushParams()`: reads `soundSettings.state.value` and `player?.currentMediaItem?.mediaId?.toLongOrNull()` → gain entry; calls `dspProcessor.setParams(DspCore.Params(eqEnabled = s.eqEnabled, bassDb = s.bassDb, trebleDb = s.trebleDb, normalizationEnabled = s.normalizationEnabled, trackGainDb = gain?.gainDb ?: 0f, trackPeakDb = gain?.peakDb))`. A song with no row gets `0f` / `null` (with normalization on this is still 1.0 gain because 0 capped at 0 = 0 dB).

- [ ] **Step 1: Implement `SonaraDspProcessor`** (thin wrapper over `DspCore`; confirm buffer write/position pattern against Media3's `ToInt16PcmAudioProcessor` / `ChannelMappingAudioProcessor`).
- [ ] **Step 2: Wire `PlaybackService`** (renderers factory, listener, SoundSettings collector, `pushParams`).
- [ ] **Step 3: Verify compilation**

Run: `.\gradlew.bat :app:compileDebugKotlin --console=plain`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Run unit tests**

Run: `.\gradlew.bat :app:testDebugUnitTest --console=plain`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/dev/sonara/player/audio/SonaraDspProcessor.kt app/src/main/java/dev/sonara/player/playback/PlaybackService.kt
git commit -m "wire DSP audio processor into ExoPlayer playback"
```

---

### Task 8: Settings Sound section

**Files:**
- Modify: `app/src/main/java/dev/sonara/player/ui/settings/SettingsViewModel.kt`
- Modify: `app/src/main/java/dev/sonara/player/ui/settings/SettingsScreen.kt`

**Interfaces:**
- Consumes: `AppPreferences` sound keys (Task 5), `LoudnessDao.observeMeasuredCount/observePlayableCount` (Task 5).
- Produces:
  - `SettingsViewModel` constructor adds `database: SonaraDatabase`; adds:
    ```kotlin
    data class LoudnessProgress(val measured: Int = 0, val total: Int = 0)
    val loudnessProgress: StateFlow<LoudnessProgress> // combine(measured, total), stateIn(WhileSubscribed(5_000))
    fun setEqEnabled(enabled: Boolean)
    fun setBassGainDb(db: Float)
    fun setTrebleGainDb(db: Float)
    fun setNormalizationEnabled(enabled: Boolean)
    ```
    (each launches `preferences.set…` in `viewModelScope`).
  - `SettingsScreen`: new `SettingsSection(title = "Sound")` placed after the Appearance section and before Recommendations:
    - `SettingToggle("Equalizer", "Gentle bass and treble boost, adjustable to taste", prefs.eqEnabled, viewModel::setEqEnabled)`
    - when `prefs.eqEnabled`: two `GainSlider`s — "Bass" bound to local state seeded from `prefs.bassGainDb`, "Treble" from `prefs.trebleGainDb`; `valueRange = -6f..6f`, `steps = 23`, value label `String.format(Locale.US, "%+.1f dB", value)`; `onValueChangeFinished` commits via `viewModel::setBassGainDb` / `setTrebleGainDb` (state seeded with `remember(prefs.bassGainDb) { mutableFloatStateOf(prefs.bassGainDb) }`).
    - `SettingToggle("Volume normalization", "Keep songs at a similar loudness. Analysis runs while charging", prefs.normalizationEnabled, viewModel::setNormalizationEnabled)`
    - when `prefs.normalizationEnabled`: status text from `loudnessProgress`: total == 0 → "Loudness analysis runs in the background while charging"; measured >= total → "All songs measured"; else "$measured of $total songs measured · continues while charging".
  - Icons/imports: add `Slider`, `mutableFloatStateOf`, `Locale` as needed; keep existing `SettingToggle` styling and `SettingsSection`.

- [ ] **Step 1: Extend `SettingsViewModel`** with progress flow and four setters.
- [ ] **Step 2: Add the Sound section + `GainSlider` composable** to `SettingsScreen`.
- [ ] **Step 3: Verify compilation and tests**

Run: `.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest --console=plain`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/dev/sonara/player/ui/settings/SettingsViewModel.kt app/src/main/java/dev/sonara/player/ui/settings/SettingsScreen.kt
git commit -m "add Sound settings UI for EQ and loudness normalization"
```

---

### Task 9: README and full verification

**Files:**
- Modify: `README.md` (features list + Known limitations line 183 that currently lists "equalizer"; add a short Sound/EQ/normalization feature note and state that hi-res/bit-perfect output is not offered).

- [ ] **Step 1: Update README** — add a bullet in Features describing automatic bass/treble EQ and loudness normalization (on by default, customizable in Settings → Sound, analysis on-device while charging, works with ReplayGain/R128 tags). In Known limitations replace "equalizer" mention with "no hi-res/bit-perfect output" (and keep the other limitations: "No tag editing, lyrics, hi-res/bit-perfect output, Android Auto, streaming, or accounts.").
- [ ] **Step 2: Run the full test suite and build**

Run: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain`
Expected: BUILD SUCCESSFUL; all tests pass (existing + Biquad 4, EbuR128 6, DspCore 5, ReplayGainTags 5).

- [ ] **Step 3: Review the diff for accidental leftovers** (`git status --short`, `git diff main --stat`) and ensure no unrelated files changed.
- [ ] **Step 4: Commit**

```bash
git add README.md
git commit -m "document sound EQ and loudness normalization"
```

---

## Self-review checklist (for the executor)

- Every design item is covered: DSP chain (Tasks 1–3, 7), tag-first loudness + background EBU R128 scan (Tasks 2, 4, 6), DB/prefs (Task 5), playback wiring (Task 7), settings UI (Task 8), README/build (Task 9), out-of-scope items untouched (no hi-res, presets, album gain, manual scan).
- Device check after implementation (not automatable here): install debug APK, confirm playback does not stutter with EQ on, settings persist after restart, and charging scan fills progress for untagged songs.
