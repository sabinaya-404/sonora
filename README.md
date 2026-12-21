<p align="center">
  <img src="docs/assets/banner.svg" alt="Sonora banner" width="100%"/>
</p>

<h1 align="center">Sonora</h1>

<p align="center">
  <b>Aesthetic YouTube Music client for Android</b><br/>
  Stream YouTube Music in an Apple Music-inspired interface, and play your local library too.
</p>

<p align="center">
  <a href="https://github.com/sabinaya-404/sonora/releases"><img alt="Latest release" src="https://img.shields.io/github/v/release/sabinaya-404/sonora?style=for-the-badge&labelColor=0d1117&color=FA2D48"/></a>
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/github/license/sabinaya-404/sonora?style=for-the-badge&labelColor=0d1117&color=FA2D48"/></a>
  <img alt="Platform" src="https://img.shields.io/badge/Platform-Android%2012%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117"/>
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=0d1117"/>
</p>

> [!IMPORTANT]
> Sonora is not affiliated with, endorsed by, or connected to YouTube, Google or Apple in any way. Use it at your own discretion.

---

## Features

| Playback | Experience |
| --- | --- |
| **YouTube Music streaming** via NewPipeExtractor, no account required | **Apple Music-inspired UI** with floating glass chrome |
| **Local music library** through MediaStore, with albums/artists grouping | **Now Playing** with artwork-tinted background and crossfading artwork |
| **Background playback** with a foreground media session | **Home feed** with recents, trending and mood sections |
| **Lock screen, notification and headset controls** | **Animated transitions** on every screen, spring-based |
| **Queue actions**: Play Next and Add to Queue | **Library search** across songs, artists and albums |
| **Shuffle and repeat** (off, all, one) | **Dark and light themes** that follow the system |
| **Queue and position restore** after process death | **iOS-style rubber-band overscroll** |
| **Expired stream URL recovery** (re-resolve on 403) | **Home, Library and Search** tabs with pagination |

> [!NOTE]
> YouTube Music access uses an unofficial route (NewPipeExtractor talks to YouTube's InnerTube API). It can break without notice when YouTube changes something.

---

## Download

<p align="center">
  <a href="https://github.com/sabinaya-404/sonora/releases"><img alt="Download for Android" src="https://img.shields.io/badge/Download-Android-e95b5b?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117"/></a>
</p>

Grab the latest APK from [Releases](https://github.com/sabinaya-404/sonora/releases). Sideloading requires enabling "Install unknown apps" for the app you download it with.

Requires Android 12 (API 31) or newer.

---

## Build from source

Requirements: JDK 17, Android SDK platform 37, build-tools 36.0.0.

```sh
./gradlew :app:assembleDebug
```

Install on a connected device:

```sh
./gradlew :app:installDebug
```

`local.properties` holds your SDK path and is not committed.

### Modules

| Module | Responsibility |
| --- | --- |
| `app` | Android shell, MediaStore library, Media3 playback service/controller, UI |
| `designsystem` | Colors, typography, shapes and theme |
| `core:model` | Domain models, snapshot codec, metadata mapping |
| `sources` | Provider contract and the YouTube Music provider (NewPipeExtractor) |

---

## Contributing

Issues and pull requests are welcome. Keep changes focused, follow the existing Conventional Commits style, and make sure the checks pass before opening a PR:

```sh
./gradlew test lintDebug :app:assembleDebug :app:assembleRelease
```

---

## Disclaimer & Legal Notice

Sonora is an independent, community-driven third-party audio player and client. It is **not** associated with Google LLC, YouTube Music, Apple Inc., or any of their parent companies.

- **No media hosting:** Sonora does not host, upload or store copyrighted music files. It scans local device storage and streams media from public APIs.
- **Fair use and API usage:** This software is for personal research, educational and fair-use purposes. You are responsible for how your usage aligns with your local copyright laws and YouTube's Terms of Service.
- **No ad-blocking guarantee:** Sonora does not guarantee permanent bypasses or modifications of any commercial platform's conditions.
- **Copyleft:** Sonora is free software under GPLv3. The license does not forbid selling or redistributing copies, but any distribution must come with the Corresponding Source under the same license.

---

## License

This project is licensed under the **GNU General Public License v3.0 (GPLv3)**. See [LICENSE](LICENSE) and [NOTICE](NOTICE) for details.
