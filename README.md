# Sonora

Sonora is a standalone Android music player with a classic music-app visual direction:
full-bleed artwork, artwork-derived backgrounds, and a focused playback experience.

## Status

M3 local playback foundation plus the first provider and interface work: MediaStore
discovery, Android 12+ media permissions, track metadata/artwork retrieval,
Media3/ExoPlayer playback, a MediaSessionService, and queue/position persistence.
The interface now uses an Apple Music-inspired tabbed shell (Library and Search)
with a mini-player and full player screen. YouTube Music search and playback are
implemented in the `sources` module through the unofficial InnerTube API; see the
playback notes below. On-device playback of YouTube Music streams still needs
verification on a physical phone.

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
- `sources`: provider contract plus the YouTube Music InnerTube provider (search and stream resolution).

`app` depends on `core:model` for the playback domain and on `designsystem` for the UI.

## Playback notes

- Local audio is read from `MediaStore.Audio.Media` on the I/O dispatcher, excluding
  alarms, notifications, and ringtones. Android 13+ uses `READ_MEDIA_AUDIO`; older
  devices use `READ_EXTERNAL_STORAGE` up to API 32. Notification permission is
  requested for media notifications.
- Playback uses ExoPlayer with a `ContentDataSource` for local content, a
  `MediaSessionService` with foreground service type `mediaPlayback`, and Media3
  notification/lock-screen controls. Queue and playback position are persisted in
  DataStore and restored when the playback service starts.
- The current UI has Library and Search tabs, a mini-player, and a full player
  screen with play/pause, next/previous, and seeking.
- YouTube Music uses the unofficial InnerTube API: search goes through the
  `WEB_REMIX` client on music.youtube.com, and audio formats are resolved through
  the `ANDROID_VR` client on www.youtube.com, which returns direct audio URLs.
  Stream URLs expire after a few hours and are resolved again on each play. This
  route is unofficial and can break without notice when YouTube changes it.

## Verification

The M3 implementation was checked with JVM unit tests, `:app:compileDebugKotlin`,
`:app:lintDebug`, and `:app:assembleDebug`. No physical device or emulator was
available in this session, so runtime playback, background service lifecycle,
notifications, permissions, audio focus, Bluetooth, and media-store behavior were
not physically verified.

## License

Apache-2.0. See `LICENSE` and `NOTICE`.
