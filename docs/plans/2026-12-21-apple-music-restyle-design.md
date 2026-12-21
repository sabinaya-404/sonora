# Apple Music dark restyle — design

Date: 2026-12-21
Status: awaiting user approval

## Intent and why

Sonora currently reads as a light Material app with floating pill chrome, even on the
Home screenshots taken from the emulator. The reference Apple Music screens the user
shared are dark throughout: pure-black backgrounds, a flat bottom block where the
mini-player sits directly on the tab bar, and a Now Playing screen tinted from the
artwork with large white transport glyphs.

The user asked for the whole UI restyled to match those references as closely as
Android allows ("match it pixel perfect like apple music", then chose the
dark-replica approach over dark+light or layout-only).

Honest constraint: literal pixel-for-pixel identity with the reference platform is
not reachable on Android. SF Pro is unavailable, text rendering and blur differ, and
Apple assets are proprietary. The achievable target, and the success bar for this work, is: same
layout, spacing, colors, corner radii, type scale and glyphs as the references at
the same screen size, so a side-by-side screenshot reads as the same design.

## Goals

- Dark everywhere, matching the references: black backgrounds, dark gray surfaces,
  white primary text, gray secondary text, Apple Music red accent (`#FA2D48`).
- Bottom chrome matches the references: one fused, flat, full-width block containing
  the mini-player row directly above a labeled tab bar. No floating pills, gaps,
  shadows, or pill borders.
- Home, Library and Search tabs restyled to Apple dark patterns (large titles,
  grouped inset lists, dark search field and chips, hairline separators).
- Now Playing restyled to the references: artwork-tinted gradient background,
  inline rounded artwork, left-aligned title/artist, thin scrubber, very large
  white transport glyphs, thin volume slider.
- No behavior regressions: playback, queue actions, search, shuffle/repeat, swipe-up
  expand and accessibility labels keep working.

## Non-goals

- Album and song detail pages like the references (credits, "View Lyrics",
  Lossless badges): Sonora has no album pages, and those features are parked in
  `Milestone/Features.txt`. Library detail lists get the dark row styling only.
- Light mode: the app becomes dark-only, as chosen. No parallel light styling.
- Lyrics, AirPlay and credits buttons in Now Playing: no dead/fake buttons.
- New features of any kind. This is a visual restyle of existing screens only.

## Anti-goals

- Keeping the floating-pill chrome in any form (including the scroll-collapsed pill).
- Fake controls that do nothing when tapped.
- Copying Apple logos, the Apple Music app icon, or other proprietary assets.
  Glyphs are redrawn in the existing `SonoraIcons.kt` style.
- Sacrificing accessibility: every icon-only control keeps a content description,
  and touch targets stay at least 44dp where the references allow.

## Current state (what the restyle touches)

- `designsystem/.../SonoraTheme.kt` already defines Apple-ish colors: light scheme
  on white, dark scheme with `background #000000`, `surface #1C1C1E`,
  `surfaceVariant #2C2C2E`, `primary #FA2D48`. It follows the system theme, which is
  why the emulator (light system mode) renders white. Typography is the Material
  default.
- `SonoraScreen.kt` renders chrome as two floating pills (mini-player pill above a
  navigation pill, both with horizontal padding, border and shadow), plus a
  scroll-collapsed single pill. The just-fixed bottom anchoring
  (`84af0f4`) stays; the pill styling goes.
- `PlayerScreen.kt` (`FullPlayerScreen`) uses a full-bleed artwork backdrop with a
  black gradient, title/artist pinned near the bottom, a circular 72dp play/pause
  hit area with a 36dp glyph, and 28dp prev/next glyphs.

## Approaches considered

1. **Dark replica everywhere (chosen).** Always-dark theme, fused bottom bar,
   Apple-pattern tabs and Now Playing. Closest to the references; largest pass,
   done screen-by-screen in separate commits.
2. **Dark and light matched.** Pixel-close both modes following the system theme.
   Roughly double the theme/layout work; the references shared are dark. Rejected
   by the user in favor of 1.
3. **Layout only, keep themes.** Reposition/resize player and chrome, keep floating
   pills and light mode. Fastest, but still would not look like the screenshots.
   Rejected.

## Design specs

### Global theme

- `SonoraTheme` always uses the dark scheme, ignoring the system setting. The light
  scheme values may remain in the file unused or be removed; nothing renders light.
- Background `#000000`; grouped/list surfaces `#1C1C1E`; raised surfaces and chips
  `#2C2C2E`; separators `outlineVariant` at reduced alpha or `#38383A`.
- Text: primary `#F5F5F7` (existing `onSurface`), secondary `#A1A1A6`
  (existing `onSurfaceVariant`), accent `#FA2D48` for the selected tab, shuffle/
  repeat active state, and destructive/error text stays red.
- Type scale (Roboto standing in for SF; sizes/spacing are the spec): large title
  34sp bold with tight leading; section titles 22sp bold; row titles 16–17sp
  regular/medium; secondary text 13–15sp; tab labels 10sp; scrubber times 11sp.
- Artwork radii: list thumbnails 6dp, cards 12dp, Now Playing artwork 10dp,
  mini-player artwork 6dp.
- No Material ripple highlight on bottom-bar, mini-player or transport controls
  (indication disabled there); press feedback is opacity only where already present.

### Bottom chrome (fused bar)

- One full-width container anchored to the bottom of the screen (above the
  navigation-bar inset), background `#1C1C1E` at near-full opacity, with a 0.5dp
  hairline separator on its top edge. No horizontal screen padding, no gap above
  the tab bar, no shadow or border stroke.
- Mini-player row (only when a track is loaded): height 56dp. Artwork 40dp square,
  6dp radius, 12dp from the left; title 15sp medium white, artist 13sp gray on the
  next line, both single-line ellipsis; right side has next-track and play/pause
  glyphs (~26dp, white) with at least 44dp touch targets. Tapping the row (or
  swiping up, existing gesture) opens Now Playing; the play/pause glyph toggles.
- Tab bar row directly under the mini-player row (or alone when nothing is loaded):
  three tabs — Home, Library, Search (our three destinations; Apple's five-tab
  layout is not copied because the extra destinations do not exist). Each tab is an
  icon (~24dp) over a 10sp label. Selected tab is `#FA2D48`, unselected is gray
  (`#98989D`-range). Total bar height ~56dp plus the navigation inset.
- The scroll-collapsed chrome state is removed. The bar is always the full
  mini-player + tabs block, as in the references. Scrolling no longer changes chrome.
- Tab content bottom padding becomes the bar height (mini-player row if a track is
  loaded, plus tab bar, plus bottom inset) so the last list item can scroll clear.

### Home tab

- Pure black background. Large title at the top (34sp bold; text remains "Home").
- Mood chips row: dark (`#2C2C2E`) rounded-rectangle chips, ~10dp radius, 15sp
  label, horizontally scrollable as today.
- "Recents" section title 22sp bold. Rows: 56dp artwork (6dp radius), 16sp white
  title, 14sp gray artist, gray duration and overflow affordance on the right —
  same information as today, dark colors.
- "Trending on YouTube Music": horizontal cards with square artwork (12dp radius),
  15sp title and 13sp gray artist underneath, as today, on black.
- Loading shimmer colors switch to the dark surfaces automatically via the theme.

### Library tab

- Large title "Library". The grouped sections (Playlists, Artists, Albums, Songs)
  become an inset grouped list: a `#1C1C1E` rounded (10dp) group with 16dp side
  margins, 52dp rows, hairline separators inset from the left, white 17sp labels,
  gray count, and a gray chevron. Section glyphs keep their existing tinted icons.
- Detail lists (song/artist/album tracks): plain rows on black with hairline
  separators, artwork 56dp/6dp, white titles, gray artists — consistent with Home
  rows. No Play/Shuffle header buttons and no album hero (non-goal above).

### Search tab

- Large title "Search". The query field becomes a dark pill (`#2C2C2E`, 10dp radius)
  with a magnifier glyph and gray placeholder; the separate Search button is
  removed (search runs on IME action and clear/cancel affordances, as the field
  already supports). Clear (×) affordance keeps its content description.
- Filter chips (Songs/Videos): dark gray pills; selected chip uses white background
  with black text (Apple-style inverted selection) and carries the same selected
  semantics as today.
- Results use the same dark row style as Library/Home. "Load more" and its spinner
  remain, tinted for dark. Empty/error states keep their current copy.

### Now Playing (`FullPlayerScreen`)

- Background: vertical gradient tinted from the artwork's dominant color (darkened
  toward black at the bottom), replacing the photo-backdrop-plus-black-gradient.
  Local tracks already pass an artwork `Bitmap`; YouTube tracks only have a URL, so
  the screen must obtain a bitmap for both (Coil) and sample a dominant/average
  color off the main thread, falling back to `#1C1C1E` when no artwork loads.
  Exact sampling algorithm is the builder's call (average color is acceptable).
- Top row: chevron-down (close) at the left, overflow ("...") at the right opening
  the same actions menu pattern used elsewhere (Play Next / Add to Queue). Both
  white, 44dp targets.
- Artwork: inline, centered, width = screen width minus 48dp, square, 10dp radius,
  below the top row. It no longer bleeds to the screen edges.
- Title block (left-aligned, 24dp margins): title 20sp bold white, artist 17sp
  gray (`white 60%`), single line each. No trailing control on the title row.
- Scrubber: thin track (~3dp) in white at 30%, progress in full white, 11sp gray
  time labels at both ends (elapsed left; remaining right, as today). No thumb
  circle like Apple's.
- Transport row: previous, play/pause, next centered with no circular background.
  Glyph sizes: play/pause ~56dp, previous/next ~44dp, all white. Buffering still
  shows a white spinner in place of the play/pause glyph.
- Shuffle/repeat: one small glyph each (shuffle left, repeat right) on their own
  row under the transport controls, gray when off, accent red when active
  (repeat-one shows the existing one-shot affordance). This matches the compact
  shuffle/repeat pills in the references' queue view without inventing a queue UI.
- Volume row: small speaker glyphs at both ends with a thin slider between them,
  white/gray as the scrubber. Omitted only if it cannot be kept functional.
- No bottom icon row (lyrics/airplay/queue icons in the references): those
  destinations do not exist yet and dead buttons are an anti-goal.

### Motion and accessibility

- Existing open/close transitions and swipe-up expand are preserved; only the
  chrome/pill shapes change. The bottom bar itself does not animate on scroll
  (collapsed state removed).
- All icon-only controls keep content descriptions. Selected-tab and toggle states
  keep their semantics. Dark-on-dark contrast must stay equivalent to today's
  dark scheme (secondary text on black is `#A1A1A6`, already AA for large/regular
  text at these sizes).

## Decisions made by the user

- Restyle everything, not just Now Playing/chrome.
- Dark replica everywhere (approach 1): always-dark, matching the shared references.
- Target is as pixel-close as Android allows (same layout/spacing/colors/glyphs).

## My calls (builder may adjust within these bounds)

- Always-dark via the existing dark color values in `SonoraTheme`.
- Three tabs labeled Home/Library/Search in Apple's tab-bar pattern.
- Collapsed-on-scroll chrome removed; bar height drives list bottom padding.
- Search button removed in favor of IME-search + clear; selected filter chip is
  inverted (white on black text).
- Now Playing tint from average/dominant artwork color with `#1C1C1E` fallback.
- Shuffle/repeat as a small glyph row under transport; no lyrics/airplay row.
- Now Playing overflow ("...") lives only in the top row at the right; the title
  row has no trailing button (settled in builder check).

## Left to the builder

- Exact dominant-color sampling (simple average is fine) and where the bitmap load
  for YouTube artwork lives (`PlayerScreen` vs `UiCommon` helper).
- Precise dp values within ±2dp of the specs above, tuned against emulator
  screenshots.
- Whether unused light-scheme code is deleted now or left harmless.
- Commit slicing, following the repo's one-change-per-commit habit and
  Conventional Commits prefixes.

## Suggested commit sequence (for the plan step)

1. `feat: force dark Apple theme` — theme always dark, typography adjustments.
2. `refactor: replace floating pills with fused bottom bar` — chrome only.
3. `style: restyle home library and search for dark` — tab screens.
4. `style: restyle now playing to match apple music` — player screen + tint.
5. Fixes from emulator screenshot review, as needed.

## Reference screenshots

The targets are the five Apple Music screenshots the user posted in this
conversation on 2026-12-21 (song page with credits, song page beside Now Playing,
album page beside the queue view, album page beside Now Playing, and three tinted
Now Playing screens). They were captured on the user's phone, so their capture
resolution is not the tuning target. Tuning is by proportion at the emulator's
1080x2400 / 420dpi (Pixel 6 profile) size: same relative layout, spacing and
sizes, not literal captured pixels. No files were added to the repo for this.

## Verification

- `./gradlew.bat test :app:assembleDebug` (and `:app:lintDebug` before pushing).
- Emulator screenshots (headless `sonora_pixel`, swiftshader) of Home with a track
  loaded, Library groups, Search, and Now Playing, compared side-by-side with the
  reference screenshots at the same 1080x2400 size.
- Regression spot-checks on the emulator: play/pause/next/previous, seek, shuffle,
  repeat, swipe-up expand, tab switching, search submit/clear.
- Commits stay local until the user asks to push, per standing instructions.
