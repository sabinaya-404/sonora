# Developing Sonora

Notes for contributors. End users only need the app from [Releases](../README.md#download).

## Requirements

- JDK 17
- Android SDK platform 37 and build-tools 36.0.0
- A device or emulator for runtime checks (Android 12 / API 31 or newer)

`local.properties` holds your SDK path and is not committed.

## Build

```sh
./gradlew :app:assembleDebug
```

Install the debug build on a connected device:

```sh
./gradlew :app:installDebug
```

Signed release builds use the keystore supplied through `SONORA_RELEASE_*`
environment variables (or `sonora.release.*` Gradle properties). Without those
credentials a release build fails instead of falling back to debug signing.

## Checks

Run before opening a pull request:

```sh
./gradlew test lintDebug :app:assembleDebug :app:assembleRelease
```

## Modules

| Module | Responsibility |
| --- | --- |
| `app` | Android shell, MediaStore library, Media3 playback service/controller, UI |
| `account` | Authenticated InnerTube session (InnerTubeX), signed-in Home and library reads |
| `designsystem` | Colors, typography, shapes and theme |
| `core:model` | Domain models, snapshot codec, metadata mapping |
| `sources` | Provider contract and the YouTube Music provider (NewPipeExtractor) |

## Notes

- YouTube Music access goes through NewPipeExtractor, an unofficial route to
  YouTube's InnerTube API. Stream URLs expire, so playback resolves a fresh URL
  on demand.
- The UI follows an Apple Music-inspired design; keep the existing design
  language when adding screens.
