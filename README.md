# Sonora

Sonora is a standalone Android music player with a classic music-app visual direction:
full-bleed artwork, artwork-derived backgrounds, and a focused playback experience.

## Status

M3 local playback foundation plus the first provider and interface work: MediaStore
discovery, Android 12+ media permissions, track metadata/artwork retrieval,
Media3/ExoPlayer playback, a MediaSessionService, and queue/position persistence.
The interface now uses an Apple Music-inspired tabbed shell (Home, Library, and Search)
with a mini-player, a full player screen, and a thin scrubber. YouTube Music search
and playback are implemented in the `sources` module with NewPipeExtractor; see the
playback notes below. Search and playback were verified on a physical phone
(Xiaomi 2201117TG, Android 13).

M2 foundation: Gradle build, module boundaries, design tokens, domain/provider
contracts, and the initial themed launcher.

## Identity

- Package: `app.sonora.music`
- Min SDK: 31 (Android 12)
- Compile SDK: 37
- Target SDK: 36
- Language: Kotlin
- UI: Jetpack Compose

## Requirements

- JDK 17
- Android SDK platform 37 (API 37) and build-tools 36.0.0
- A device or emulator for runtime checks

## Build

```text
./gradlew :app:assembleDebug
```

Install the debug build on a connected device:

```text
./gradlew :app:installDebug
```

`local.properties` contains the local SDK path and is not committed.

## Modules

- `app`: Android shell, MediaStore music library, Media3 playback service/controller,
  and composition root.
- `designsystem`: color, typography, shape, and theme foundation.
- `core:model`: pure Kotlin domain models, queue logic, snapshot codec, and metadata mapping.
- `sources`: provider contract plus the YouTube Music provider backed by NewPipeExtractor (search and stream resolution).

`app` depends on `core:model` for the playback domain, on `designsystem` for the UI,
and on `sources` for the YouTube Music provider.

## Playback notes

- Local audio is read from `MediaStore.Audio.Media` on the I/O dispatcher, excluding
  alarms, notifications, and ringtones. Android 13+ uses `READ_MEDIA_AUDIO`; older
  devices use `READ_EXTERNAL_STORAGE` up to API 32. Notification permission is
  requested for media notifications.
- Playback uses ExoPlayer with a data-source factory that routes local `content://`
  URIs to a content source and `https://` URIs to an HTTP source, a
  `MediaSessionService` with foreground service type `mediaPlayback`, and Media3
  notification/lock-screen controls. Local queue and playback position are persisted
  in DataStore and restored when the playback service starts. YouTube Music tracks
  are not restored from the snapshot because their stream URLs expire; they appear
  in Recents on Home instead.
- The current UI has Home, Library, and Search tabs in a floating pill bar, a pill
  mini-player (which collapses into circular buttons while scrolling), and a
  full-screen player with full-bleed artwork. Home shows search entry points
  (mood chips), recently played tracks, and trending songs.
- YouTube Music uses NewPipeExtractor, which talks to YouTube's unofficial
  InnerTube API, deciphers stream signatures, and handles throttling parameters.
  Search requests song results, and playback resolves a fresh audio stream URL on
  each play because URLs expire after a few hours. This route is unofficial and
  can break without notice when YouTube changes it.

## Verification

Checked with JVM unit tests, `:app:lintDebug`, and `:app:assembleDebug`. On a
physical phone (Xiaomi 2201117TG, Android 13), the app launches without crashing,
YouTube Music search returns results, and a searched track plays in the
background media session. Background playback after task removal, notifications,
lock-screen controls, Bluetooth, and audio-focus interruptions have not been
re-verified since the provider change.

## License

GPL-3.0. See `LICENSE` and `NOTICE`.
