# Testing and benchmarks

Results are always labelled with where they came from: **CI (JVM)**, **emulator (CI, SwiftShader GPU)** or **physical Galaxy S24**. No S24 number in this repository was produced without a device.

## Automated

| Suite | Where | What |
|---|---|---|
| `PhysicsTest` | JVM | Spring ↔ unit-mass ODE, closed-form solution, settle time, momentum projection, rubber band, detent choice, smoothstep |
| `GeometryTest` | JVM | Lamé points on the curve, 45° inset = circular corner, zero curvature at the tangent (G2) |
| `SearchAndStatsTest` | JVM | Photon parsing, dedupe and subtitles, haversine, distance/coordinate formatting, nearest-rank percentiles |
| `StyleTest` | JVM | Light/dark layer parity, unique IDs, single source, valid font stacks, POI expression coverage |
| `OpticalGlassTest` | Emulator (API 34) | AGSL compiles, every uniform exists, refraction magnifies the pattern, refracted image follows moving content |
| `AppScreenshotTest` | Emulator (API 34) | Real app with live tiles: home, pan, medium, large, back, in light and dark; asserts MapLibre runs in TextureView mode |

CI uploads the APKs, the lint/test reports and the emulator screenshots as workflow artifacts.

## Physical S24 checklist (owner)

Install `BananaMaps-0.1.0-release.apk` (see README). Use the release build for anything performance-related: debug Compose builds are several times slower.

**First launch / permissions**
- [ ] The app opens on San Francisco's Ferry Building with no permission prompt.
- [ ] Tapping the location button shows the system prompt. Allowing it centres on you with the blue dot, white ring, accuracy halo and heading beam.
- [ ] Tapping again switches to heading mode (the map rotates with you). Panning the map exits tracking.
- [ ] With location denied: a "Location Not Allowed" card appears. After "Don't ask again", the card offers Settings.
- [ ] With Location turned off in quick settings: the "Location Services Are Off" card appears.
- [ ] Airplane mode: the map shows cached tiles or background colour, search says "You're offline", and nothing crashes.

**Mandatory optical test (BM-04)**
- [ ] Pan slowly so a high-contrast road (e.g. The Embarcadero) passes under the top-right glass controls. The road must **bend continuously at the lens edge** and **move in real time**.
- [ ] The control icons stay perfectly sharp.
- [ ] Drag the sheet up and down over roads. Roads under the sheet's rim bend, and the text in the sheet stays sharp.
- [ ] "© OpenStreetMap" stays visible and is never covered by glass.
- [ ] Compare **Map ▸ Optical Liquid Glass** on and off. "Off" must look clearly different (opaque fallback).
- [ ] Press and hold a glass button: the material swells slightly and settles with a soft wobble.

**Sheet**
- [ ] Slow drag follows the finger 1:1. A flick up from collapsed goes to medium, a flick up from medium goes to large, a flick down collapses.
- [ ] Dragging past the top or bottom resists (rubber band) and springs back.
- [ ] Tapping the search field expands to large and opens the keyboard. Back closes the keyboard and the search, then collapses.
- [ ] Results appear while typing (about 0.35 s after the last keystroke). Tapping a result flies the map there and drops the red balloon.
- [ ] Place card → Save as Home or Work → the Home and Work shortcuts open it again.
- [ ] Floating controls fade and shrink as the sheet rises and are gone by the medium detent.

**Appearance**
- [ ] Map ▸ Light / Dark / Automatic switches the map style and every material without restarting.
- [ ] System dark mode with Automatic follows the system.
- [ ] Rotate the phone to landscape and back, and lock and unlock: the map keeps its position and the sheet a sensible detent.

**Performance (record with the HUD: long-press the map button, or Map ▸ Performance HUD)**
- [ ] HUD "Display" shows 120 Hz. If not, note the S24 "Motion smoothness" setting.
- [ ] Run each scenario for 30 s and screenshot the HUD:
  1. Idle map (no touch)
  2. Continuous slow pan at z15 over San Francisco
  3. Pinch zoom z12 ↔ z17 repeatedly
  4. Drag the sheet collapsed ↔ large repeatedly over the map
  5. Pitch to 3D at z16.5 and rotate
- [ ] For each, note UI p50/p95/p99, "over budget" and MAP p50/p95/p99.
- [ ] After 10 minutes of scenario 2, note whether the back of the phone is warm or hot, and whether the HUD's Hz drops (thermal throttling).

For deeper traces: `adb shell dumpsys gfxinfo app.bananamaps framestats` and a Perfetto trace with `gfx`, `view`, `hwui` and `freq` categories. Perfetto's FrameTimeline does not fully cover TextureView content (see BM-04), so MapLibre's own render time (the HUD's MAP line) is the map-side metric.

## Benchmark targets

| Metric | Target 60 Hz | Target 120 Hz |
|---|---|---|
| UI frame p95 | ≤ 16.7 ms | ≤ 8.3 ms |
| UI frames over budget | < 1% | < 5% |
| Map render p95 (GL thread) | ≤ 10 ms | ≤ 6 ms |
| Cold start to first map frame | < 1.5 s on Wi-Fi | n/a |

The 120 Hz targets are deliberately provisional. 60 Hz is the 0.1 gate.
