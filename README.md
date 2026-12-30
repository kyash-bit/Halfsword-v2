# Ironbound

[![Release APK](https://github.com/kyash-bit/Halfsword-v2/actions/workflows/release.yml/badge.svg)](https://github.com/kyash-bit/Halfsword-v2/actions/workflows/release.yml)

A 15th-century physics-driven medieval sword-dueling game for Android built with Kotlin and Jetpack Compose.

## Cutscene

[![Ironbound Cutscene](docs/ironbound_cutscene.gif)](docs/ironbound_cutscene.mp4)

> Click the preview above or [watch the 720p HD cutscene with audio (MP4)](docs/ironbound_cutscene.mp4).

## Download

Grab the latest APK from [GitHub Releases](https://github.com/kyash-bit/Halfsword-v2/releases), or download the build artifact from any run of the [Release APK workflow](https://github.com/kyash-bit/Halfsword-v2/actions/workflows/release.yml).

## Features

- **Physics-driven combat:** Spring-damper blade control, directional slashes, thrusts, kicks, guard stances, and one-handed / half-sword grip switching.
- **14 weapons:** Longsword, Arming Sword & Shield, Falchion & Buckler, Kriegsmesser, Estoc, War Mace, War Hammer, Battle Axe, Billhook, Boar Spear, Halberd, Poleaxe, Greatsword, and Rondel Dagger.
- **8 armor tiers & endless levels:** Handcrafted ladder from Peasant to Grand Champion (Levels 1–8), followed by infinite scaling champions and boss duels every 5 levels.
- **Mythic Crimson Wyrm & LAN Duels:** Dynamic dragon events with truce mechanics, swoop mauls, dragon gore, and mount-and-slay struggles, plus two-player Wi-Fi/hotspot LAN duels.
- **Procedural audio:** Real-time synthesized PCM foley for steel clashes, swings, hits, and impacts.
- **Persistent progress:** Saves progress locally via Jetpack DataStore.

## Build & Test

Requires JDK 21 and Android SDK API 37 (`platforms;android-37.0`, `build-tools;37.0.0`).

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
