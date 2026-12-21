# Apple Music Dark Restyle Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restyle every Sonora screen to the dark Apple Music references: always-black theme, fused flat bottom bar (mini-player + labeled tabs), Apple-pattern Home/Library/Search, and a tinted inline-artwork Now Playing screen.

**Architecture:** Four sequential tasks, one commit each: theme, bottom chrome, tab screens, Now Playing. Each task compiles and is screenshot-verified on the `sonora_pixel` emulator (1080x2400, swiftshader headless) before the next starts, so a visual regression is attributable to one commit.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Coil 2.7.0 (`io.coil-kt:coil-compose`), Media3 (unchanged). No new dependencies.

**Spec:** `docs/plans/2026-12-21-apple-music-restyle-design.md`

## Global Constraints

- Always dark: background `#000000`, list surfaces `#1C1C1E`, raised/chips `#2C2C2E`, accent `#FA2D48`, primary text `#F5F5F7`, secondary text `#A1A1A6`. System light mode must render identically dark.
- Artwork corner radii: list thumbnails 6dp, cards 12dp, Now Playing 10dp, mini-player 6dp.
- No new dependencies, no new features, no fake/dead buttons (no lyrics/airplay/queue buttons in Now Playing). Album/song-page chrome from the references is out of scope.
- Every icon-only control keeps a content description; touch targets stay ≥44dp.
- Conventional Commits, lowercase after prefix, no AI attribution trailers. Commits stay local; do not push unless the user asks.
- `minSdk` is 31; Coil is 2.7.0 (`ImageLoader`, `ImageRequest`, `allowHardware(false)` for bitmap sampling).

## Review Focus

- **No artwork available** (local track without art, or YouTube artwork request fails): Now Playing falls back to `#1C1C1E` tint and text stays white-on-dark readable. Pinned by the `averageTintColor` empty-input test in Task 4.
- **System in light mode**: app still renders fully dark (Task 1 screenshot check on the light-mode emulator).
- **User scrolls a tab**: bottom bar must not collapse or change height; no list jump. Checked in Task 2 screenshot (Home scrolled mid-list).
- **Very long title/artist**: one-line ellipsis in mini-player, tabs and player; overflow/transport buttons unaffected. Checked with the long "Shararat (From "Dhurandhar")" title in Task 4.
- **Keyboard open in Search**: query field stays visible above the keyboard. Task 3 adds `imePadding()` to the search list.

---

## File structure

**Modify:**
- `designsystem/src/main/java/app/sonora/designsystem/SonoraTheme.kt` — dark-forced scheme + type scale (Task 1).
- `app/src/main/kotlin/app/sonora/music/SonoraScreen.kt` — fused bottom bar replaces pills; collapsed chrome deleted; tab bottom padding from bar height (Task 2).
- `app/src/main/kotlin/app/sonora/music/HomeTab.kt`, `LibraryTab.kt`, `SearchTab.kt` — dark Apple patterns; internal `bottom = 180.dp` list padding reduced (Tasks 2–3).
- `app/src/main/kotlin/app/sonora/music/UiCommon.kt` — `TrackArtwork` corner-radius parameter (Task 3).
- `app/src/main/kotlin/app/sonora/music/PlayerScreen.kt` — tinted inline-artwork layout, transport sizes, overflow reuse (Task 4).
- `app/src/main/kotlin/app/sonora/music/SonoraIcons.kt` — only if a glyph size/style needs it; prefer existing glyphs.

**Create:**
- `app/src/test/kotlin/app/sonora/music/playback/PlayerTintTest.kt` — pure-JVM tests for `averageTintColor` (Task 4).

**Unchanged:** playback, services, sources, models, stores, navigation state.

---

### Task 1: Force dark Apple theme

**Files:**
- Modify: `designsystem/src/main/java/app/sonora/designsystem/SonoraTheme.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: `SonoraTheme(darkTheme: Boolean = true, content)` always rendering `SonoraDarkColors`; `Typography()` mapping `headlineLarge` 34sp bold, `headlineMedium` 20sp semi-bold, `titleLarge` 22sp bold, `titleMedium` 17sp, `titleSmall` 15sp medium, `bodyMedium` 15sp, `bodySmall` 13sp, `labelSmall` 10sp. Later tasks rely on these text styles.

- [ ] **Step 1: Implement the theme change**

In `SonoraTheme.kt`: change the `darkTheme` default from `isSystemInDarkTheme()` to `true` (keep the parameter so `MainActivity` is untouched), and replace `Typography()` with a `Typography(...)` built from the style sizes in Interfaces (pass only the named styles above; the rest inherit). Leave `SonoraLightColors` in place unused.

- [ ] **Step 2: Build and test**

Run: `.\gradlew.bat test :app:assembleDebug`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Screenshot-verify dark-forced**

Install on `emulator-5554`, force-stop, relaunch, wait ~10s, `adb shell screencap -p /sdcard/shot.png` + `adb pull`. Expected: black background with white text even though the emulator system theme is light. (Existing pill chrome still looks pill-shaped here; shape is Task 2.)

- [ ] **Step 4: Commit**

```bash
git add designsystem/src/main/java/app/sonora/designsystem/SonoraTheme.kt
git commit -m "feat: force dark apple theme"
```

---

### Task 2: Fused bottom bar (replace floating pills)

**Files:**
- Modify: `app/src/main/kotlin/app/sonora/music/SonoraScreen.kt`
- Modify: `app/src/main/kotlin/app/sonora/music/HomeTab.kt:113`, `LibraryTab.kt:93`, `SearchTab.kt:113` — list `contentPadding` bottom `180.dp` → `24.dp` (bottom clearance now comes only from `tabContentPadding` in `SonoraScreen`).

**Interfaces:**
- Consumes: `MiniPlayerPill` swipe-up `detectVerticalDragGestures` logic and `NavPillItem` semantics (`Role.Tab`, content description = label) from the current file.
- Produces:
  - `BottomBar(track: Track?, artwork: Bitmap?, isPlaying: Boolean, selectedTab: Int, onOpen: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, onSelect: (Int) -> Unit)` — full-width container, `#1C1C1E` background, 0.5dp top hairline, `navigationBarsPadding()`.
  - Mini row inside it (only when `track != null`): 56dp high, artwork 40dp/6dp, title `titleSmall`, artist `bodySmall` gray, next + play/pause glyphs on the right, tap and swipe-up open the player.
  - Tab row: 56dp, three weight-1 tabs, icon 24dp over 10sp label (`labelSmall`), selected `#FA2D48`, unselected `onSurfaceVariant`, no selected background, no ripple indication.
  - `tabContentPadding` bottom = system bottom inset + (56dp if a track is loaded) + 56dp.

- [ ] **Step 1: Replace the chrome implementations**

In `SonoraScreen.kt`: delete `CollapsedChrome`, `ChromeCircleButton`, `chromeSurfaceColor`, `chromeSelectedColor`, `chromeBorderColor`, `NavPill`, `NavPillItem`, `MiniPlayerPill`, and the `collapsed`/`activeListState` derived state. Replace the `AnimatedVisibility` chrome block with `BottomBar(...)` (keep `Modifier.align(Alignment.BottomCenter)` on the `AnimatedVisibility` — that anchoring is the `84af0f4` fix and must not regress). Keep the swipe-up pointer-input logic verbatim inside the mini row. Add an `onNext` glyph button calling `viewModel::next` from `SonoraApp`. Clean now-unused imports; let the compiler find them.

- [ ] **Step 2: Single-source the bottom padding**

Change `tabContentPadding` in `SonoraApp` to the formula in Interfaces, and change the three tabs' internal list bottom padding `180.dp` → `24.dp`.

- [ ] **Step 3: Build and screenshot-verify**

Run: `.\gradlew.bat test :app:assembleDebug` — BUILD SUCCESSFUL.
Install, launch, screenshot Home. Expected: one flat dark block at the bottom, mini-player row (after tapping a track) directly above labeled tabs, status bar unobscured, no pill gap/shadow. Scroll Home mid-list and re-screenshot: bar unchanged.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/kotlin/app/sonora/music/SonoraScreen.kt app/src/main/kotlin/app/sonora/music/HomeTab.kt app/src/main/kotlin/app/sonora/music/LibraryTab.kt app/src/main/kotlin/app/sonora/music/SearchTab.kt
git commit -m "refactor: replace floating pills with fused bottom bar"
```

---

### Task 3: Dark tabs (Home, Library, Search)

**Files:**
- Modify: `app/src/main/kotlin/app/sonora/music/UiCommon.kt` (`TrackArtwork`)
- Modify: `app/src/main/kotlin/app/sonora/music/HomeTab.kt`, `LibraryTab.kt`, `SearchTab.kt`

**Interfaces:**
- Consumes: Task 1 typography, Task 2 bottom padding.
- Produces: `TrackArtwork(artworkUri: String?, artworkBitmap: Bitmap?, modifier: Modifier, cornerRadiusDp: Int = 6)` — same signature plus a defaulted radius parameter; all existing call sites keep compiling.

- [ ] **Step 1: Parameterize artwork radius**

In `UiCommon.kt` `TrackArtwork`, replace the fixed 8dp clip with `RoundedCornerShape(cornerRadiusDp.dp)` and add the parameter. Shimmer boxes already read dark surfaces from the theme; no change needed there.

- [ ] **Step 2: Home**

Large title at 34sp (`headlineLarge`); mood chips become `#2C2C2E` (`surfaceVariant`) rounded-10dp pills; Recents section title 22sp bold (`titleLarge`); recents rows keep today’s layout with 56dp artwork and gray duration/overflow. Trending cards keep 12dp artwork radius.

- [ ] **Step 3: Library grouped card**

Wrap the four `LibraryGroupRow`s + dividers in `SonoraScreen`’s counterpart here: one `Column` with `RoundedCornerShape(10.dp)` clip and `surface` (`#1C1C1E`) background, 16dp side margins, rows 52dp high, separators inset 52dp from the left (after the glyph). Keep section state/navigation exactly as today. Detail lists keep hairline dividers on black.

- [ ] **Step 4: Search field, chips, keyboard**

Replace the `OutlinedTextField` + Search `Button` + "YouTube Music" caption with a pill field: `Box` (`surfaceVariant`, 10dp radius, 44dp high) containing a magnifier glyph, `BasicTextField` (placeholder "Songs, artists, albums", IME search action wired to `onSearch`), and the existing clear-× semantics ("Clear search"). Remove the Search button. Filter chips: selected = white background/black text, unselected = `surfaceVariant`/`onSurfaceVariant`. Add `.imePadding()` to the search `LazyColumn` modifier chain so the field clears the keyboard.

- [ ] **Step 5: Build and screenshot-verify each tab**

Run: `.\gradlew.bat test :app:assembleDebug` — BUILD SUCCESSFUL.
Screenshots: Home (chips/recents), Library groups, Library > Songs detail, Search with query + filter selected, Search with keyboard open. Expected: black backgrounds, grouped `#1C1C1E` card in Library, dark pill field, inverted selected chip.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/kotlin/app/sonora/music/UiCommon.kt app/src/main/kotlin/app/sonora/music/HomeTab.kt app/src/main/kotlin/app/sonora/music/LibraryTab.kt app/src/main/kotlin/app/sonora/music/SearchTab.kt
git commit -m "style: restyle tabs for dark apple theme"
```

---

### Task 4: Now Playing tint and layout

**Files:**
- Modify: `app/src/main/kotlin/app/sonora/music/PlayerScreen.kt`
- Modify: `app/src/main/kotlin/app/sonora/music/SonoraScreen.kt` (pass the two new callbacks into `FullPlayerScreen`)
- Test: `app/src/test/kotlin/app/sonora/music/playback/PlayerTintTest.kt`

**Interfaces:**
- Consumes: Task 3 `TrackArtwork(..., cornerRadiusDp)`, existing `TrackOverflowMenu(track, onPlayNext, onAddToQueue)` in `UiCommon.kt`, existing shuffle/repeat row and volume row in `PlayerScreen.kt` (keep both, restyled only by theme).
- Produces:
  - `internal fun averageTintColor(pixels: IntArray, fallback: Color = Color(0xFF1C1C1E)): Color` — per-channel average of opaque ARGB ints, scaled by 0.35 toward black; empty input returns `fallback`.
  - `FullPlayerScreen(..., onPlayNext: (Track) -> Unit, onAddToQueue: (Track) -> Unit)` — two added parameters, existing ones unchanged.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test
fun `average of red and blue is darkened purple`() {
    val tint = averageTintColor(intArrayOf(0xFFFF0000.toInt(), 0xFF0000FF.toInt()))
    assertEquals(0.175f, tint.red, 0.01f)
    assertEquals(0f, tint.green, 0.01f)
    assertEquals(0.175f, tint.blue, 0.01f)
}

@Test
fun `empty pixels fall back`() {
    assertEquals(Color(0xFF1C1C1E), averageTintColor(intArrayOf()))
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*PlayerTintTest*"`
Expected: FAIL, unresolved reference `averageTintColor`.

- [ ] **Step 3: Implement tint resolution and the new layout**

In `PlayerScreen.kt`:
1. Add `averageTintColor` per Interfaces (ignore alpha; treat channels as 0–255 ints, scale 0.35).
2. Resolve tint in `FullPlayerScreen` with `remember(track.id)` + `LaunchedEffect(track.id, artwork)`: bitmap = the `artwork` param, else load `track.artworkUri` (through `upscaleArtworkUrl`) with Coil `ImageLoader` + `ImageRequest.Builder(context).data(url).size(64).allowHardware(false).build()` executed on `Dispatchers.IO`; downscale to 32x32, `getPixels`, `averageTintColor(...)`. Any exception/null leaves the fallback. Reset to fallback when `track.id` changes.
3. Replace `ArtworkBackdrop` (delete it) with a `Box` background `Brush.verticalGradient(0f to tint, 0.6f to tint.copy(alpha = 0.9f), 1f to Color.Black)`.
4. Restructure the column: top `Row` — close chevron-left, `Spacer(Modifier.weight(1f))`, `TrackOverflowMenu(track, onPlayNext, onAddToQueue)`. Then inline artwork `TrackArtwork(track.artworkUri, artwork, Modifier.fillMaxWidth().aspectRatio(1f).padding(top = 8.dp), cornerRadiusDp = 10)`, 24dp spacer, title (`headlineMedium`) / artist (`titleMedium`, white 60%), then the existing seek, transport, shuffle/repeat and volume rows. Remove the `Spacer(Modifier.weight(1f))` that pinned text to the bottom.
5. Transport glyphs: play/pause glyph 56dp inside the existing 72dp hit box, previous/next glyphs 44dp. No circular background anywhere.
6. In `SonoraScreen.kt`, pass `onPlayNext = viewModel::playNext, onAddToQueue = viewModel::addToQueue` to `FullPlayerScreen`.

- [ ] **Step 4: Run tests to verify they pass**

Run: `.\gradlew.bat test :app:assembleDebug`
Expected: BUILD SUCCESSFUL, `PlayerTintTest` green.

- [ ] **Step 5: Screenshot-verify the player**

Install, launch, tap the mini-player. Expected: inline rounded artwork on a tinted gradient (color visibly derived from the artwork), chevron + overflow on top, large transport glyphs, shuffle/repeat and volume rows intact. Play a track with no artwork (or block its image) — expected `#1C1C1E` fallback, still readable. Long-title track ellipsizes without covering the overflow button.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/kotlin/app/sonora/music/PlayerScreen.kt app/src/main/kotlin/app/sonora/music/SonoraScreen.kt app/src/test/kotlin/app/sonora/music/playback/PlayerTintTest.kt
git commit -m "style: restyle now playing to match apple music"
```

---

### Task 5: Full verification pass

**Files:** whichever the screenshots/photos expose; fix commits only.

- [ ] **Step 1: Full gate**

Run: `.\gradlew.bat test :app:lintDebug :app:assembleDebug :app:assembleRelease`
Expected: all BUILD SUCCESSFUL, release APK still ~5–6MB unsigned.

- [ ] **Step 2: Screenshot set against the references**

Home with track loaded, Library groups, Search results, Now Playing — side-by-side with the five reference screenshots at 1080x2400. Fix sizing/spacing deltas >2dp as separate `fix:` commits, re-screenshotting each.

- [ ] **Step 3: Regression spot-checks on the emulator**

Play/pause/next/previous/seek, shuffle toggle, repeat cycle, swipe-up expand, close chevron, tab switches, search submit + clear, overflow menu Play Next/Add to Queue. Note any failure honestly in the final report; do not claim a check passed if it was not run.

- [ ] **Step 4: Report**

Summarize commits, checks actually run, and remaining device-only items (physical phone checks). Push only if the user asks.
