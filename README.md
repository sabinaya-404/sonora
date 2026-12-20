# Sonora

Sonora is a standalone Android music player with a classic music-app visual direction:
full-bleed artwork, artwork-derived backgrounds, and a focused playback experience.

## Status

M2 foundation: Gradle build, module boundaries, design tokens, domain/provider contracts,
and a minimal themed launcher. Local playback and the full interface are M3/M4.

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

- `app`: Android shell, entry point, and composition root.
- `designsystem`: color, typography, shape, and theme foundation.
- `core:model`: pure Kotlin domain models.
- `sources`: provider contract only; no providers are implemented yet.

The player and library modules are added in M3 when their first real implementation lands,
rather than creating empty Gradle modules now.

`app` currently depends on `designsystem` only; `core:model` and `sources` are contract/model
modules that will be wired when playback/search implementation begins.

## License

Apache-2.0. See `LICENSE` and `NOTICE`.
