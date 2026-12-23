# BitChord UI attribution

Sonora's presentation layer adapts some visual code from
[BitChord](https://github.com/kushagrasinghx/BitChord), which is licensed under
the GNU General Public License v3.0 (the same license as Sonora). Each adapted
file keeps a header naming its upstream file, and `NOTICE` lists the project.

## Adapted (BitChord code, modified for Sonora)

| Sonora file | Upstream file | What was kept | What changed |
| --- | --- | --- | --- |
| `app/.../music/ArtworkMesh.kt` | `sharedUi/.../ui/player/ArtworkMeshBackdrop.kt` | 6x6 artwork mesh, seam-anchored rows, seeded rotation, 32-texel resample, baked box blur, bilinear draws | Android-only pixel access through Coil, no AutoMix ambient layers, simpler URL-keyed cache |
| `app/.../music/ArtworkPalette.kt` | `sharedUi/.../ui/theme/ArtworkPalette.kt` | Palette-based seed colours (dominant, vibrant, bottom edge) and neutral-aware HSL saturation adaptation | Reduced to the seed colours; pure-Kotlin HSL conversion so it is testable off-device |
| `app/.../music/FadingEdges.kt` | `sharedUi/.../ui/graphics/FadingEdges.kt`, `FadeCurve.kt` | Smootherstep fade curve, `DstOut` erasing on an offscreen layer | Vertical (top/bottom) variant instead of horizontal |
| `app/.../music/ThinSlider.kt` | `sharedUi/.../ui/player/ThinSlider.kt` | Hairline capsule with no thumb, thickening while dragging, one gesture loop for taps and drags | No mixing sheen, transition window or Automix pulse |
| `app/.../music/SonoraVectorIcons.kt` | `sharedUi/.../ui/icons/BitChordIcons.kt` | Vector icon family (24 viewport, 2.2 stroke, round caps/joins) and several path shapes | Subset used by the player, plus Sonora's own transport and speaker glyphs |

## Ideas adopted, implemented independently

- Artwork bottom-band colour as the wash under the artwork.
- Top-band luminance for status bar contrast (Sonora derives it from the screen state instead).

## Independently implemented (no BitChord code)

- Five-tab floating navbar, account and settings sheets, theme mode preference.
- Home "Listen Now" layout and editorial cards.
- Mini player.
- All playback, source, download, lyrics and library logic.
