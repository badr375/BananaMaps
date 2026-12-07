# Banana Maps

A personal, non-commercial native Android map app for the Samsung Galaxy S24 that aims to recreate the feel of iOS 27 Apple Maps. It uses independently licensed data and original artwork. It is not affiliated with Apple.

**Version 0.1.0:** first vertical slice. See [ROADMAP.md](ROADMAP.md) and issues BM-01 … BM-07.

## What works in 0.1.0

* Worldwide interactive vector map (MapLibre Native, OpenFreeMap/OpenStreetMap data) with an Apple-style light and dark cartography, 3D buildings when pitched, and coloured POI discs.
* **Optical Liquid Glass:** GPU refraction of the live map under the floating controls, the compass, the 3D button and the search sheet. Text and icons stay sharp. See [docs/LIQUID_GLASS.md](docs/LIQUID_GLASS.md).
* Floating glass controls: map options, location (follow → heading), 3D/2D, and a compass that appears when the map is rotated.
* Three-detent search sheet with momentum projection, a velocity-continuous spring and rubber-band overscroll.
* Live search with Photon (OSM), results, a place card with a dropped pin, recents, and Home/Work. All of it is stored on the device only.
* Location permission requested only from the location button, with clear denied and services-off states.
* Light, dark and automatic appearance. A performance HUD shows p50/p95/p99 frame times.

Not in 0.1: routing and navigation, traffic, Look Around, Flyover-style tours, satellite imagery, rich place details. See [docs/VISUAL_FIDELITY.md](docs/VISUAL_FIDELITY.md) for an honest gap list.

## Install the APK on the Galaxy S24

1. Open the latest **Android CI** run for the branch under **Actions** on GitHub, and download the artifact **BananaMaps-0.1.0-apk** (a zip).
2. Unzip it. Use `BananaMaps-0.1.0-release.apk` for testing: it is optimised (R8), arm64-only and about 17 MB. `BananaMaps-0.1.0-debug.apk` installs side by side as "app.bananamaps.debug", for diagnostics only.
3. Copy the APK to the phone and open it. Allow "Install unknown apps" for the file manager or browser you used when asked. Alternatively, from a computer: `adb install -r BananaMaps-0.1.0-release.apk`.
4. Without signing secrets configured in the repo, each CI build is signed with a different temporary key. If Android says the update conflicts, uninstall the previous Banana Maps first. See *Signing* below.

Optional: in Settings ▸ Display ▸ Motion smoothness, choose **Adaptive** so the app can run at 120 Hz.

## Build locally

Requirements: JDK 21, Android SDK with platform `android-37.2` and build-tools 37.0.0.

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

## Signing (optional)

For stable updates without uninstalling, create a keystore once (`keytool -genkeypair -v -keystore bm.jks -alias bm -keyalg RSA -keysize 4096 -validity 10000`) and add these repository secrets: `BM_KEYSTORE_BASE64` (base64 of the file), `BM_KEYSTORE_PASSWORD`, `BM_KEY_ALIAS` and `BM_KEY_PASSWORD`. Never commit the keystore.

## Documentation

* [Architecture](docs/ARCHITECTURE.md): rendering pipeline, provider boundaries, security posture
* [Liquid Glass](docs/LIQUID_GLASS.md): optics model, parameters, validation
* [Motion & math](docs/MOTION_AND_MATH.md): springs, momentum, rubber band, geodesy, statistics
* [Cartography](docs/CARTOGRAPHY.md): data, licences, style, palette
* [Testing](docs/TESTING.md): automated suites, S24 checklist, benchmark protocol
* [Visual fidelity](docs/VISUAL_FIDELITY.md): honest assessment
* [Immersive research](docs/IMMERSIVE_RESEARCH.md): Look Around and 3D tour constraints

## Credits and licences

Map data © OpenStreetMap contributors (ODbL). Tiles by OpenFreeMap, schema © OpenMapTiles. Search by Photon (komoot). Rendering by MapLibre Native (BSD-2). UI font Inter (SIL OFL 1.1, see `third_party/inter/LICENSE.txt`). Map labels in Noto Sans (SIL OFL). Icons, POI glyphs and the app icon are original to this project.

Apple, Apple Maps, iOS, Look Around and Flyover are trademarks of Apple Inc. This project uses no Apple fonts, symbols, imagery or map data.
