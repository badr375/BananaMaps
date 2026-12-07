# Banana Maps 0.1.0: architecture

Status: first vertical slice (BM-03, BM-04 and BM-07 deliverables). Everything here is provisional until ChatGPT's architecture/security review and the first Galaxy S24 test pass.

## Module layout

One Gradle module (`:app`). The packages are split along the boundaries that matter for future providers and renderers. Extra modules can be added later if build time or ownership calls for them.

```
app.bananamaps
├── MainActivity           lifecycle, permissions, 120 Hz mode request, back handling
├── AppState               single state holder (search, selection, settings, notices)
├── BananaMapsApp          screen composition: map, glass controls, sheet, overlays, HUD
├── map/
│   ├── MapController      owns MapLibre MapView/MapLibreMap, camera, location, pin
│   ├── BasemapProvider    provider boundary (OpenFreeMapProvider today)
│   ├── MapStyle           palette → MapLibre style JSON generator (light/dark)
│   └── MapImages          runtime-drawn POI discs and search balloon
├── glass/
│   ├── LiquidGlass        backdrop recorder + glass modifier node (GPU path, fallback)
│   ├── LiquidGlassShader  AGSL program (optics)
│   ├── ContinuousShape    Lamé-corner outline shared by clip and shader
│   └── GlassPress         spring-driven press interaction
├── motion/Physics         springs, momentum projection, rubber band, detent choice
├── sheet/                 SheetState (physics) and SearchSheet (UI)
├── search/                SearchProvider boundary, Photon client, PlaceStore (local only)
├── perf/FrameStats        ring buffer percentiles, window FrameMetrics monitor
└── ui/                    theme tokens, original icons, controls, compass
```

## Rendering pipeline (the key decision)

```
MapLibre GL thread ──▶ SurfaceTexture ──▶ TextureView (hwui layer)
                                             │  drawn by Compose inside AndroidView
                                             ▼
                        BackdropSourceNode.record { drawContent() }  → GraphicsLayer "backdrop"
                                             │  (an hwui RenderNode containing one
                                             │   DrawTextureLayer op — no pixel copy)
               ┌─────────────────────────────┼──────────────────────────────┐
               ▼                             ▼                              ▼
   glass layer (controls)         glass layer (sheet)           glass layer (compass …)
   record { translate; drawLayer(backdrop) }  +  RenderEffect = AGSL ∘ blur
               │
               ▼
   foreground text / icons drawn AFTER the layer, without effects → sharp
```

* **Why TextureView mode?** A `SurfaceView` (MapLibre's default) is a separate SurfaceFlinger layer. The app's render tree cannot sample it, so a `RenderEffect` or AGSL shader would only ever see a transparent hole. `MapLibreMapOptions.textureMode(true)` turns the map into an ordinary hwui texture layer that any RenderNode in the window can draw again. Of the three options in BM-04, this is option (B).
* **Cost of TextureView:** one extra GPU composition of the map texture per frame, plus a small amount of latency from the extra buffer. On a flagship GPU this is expected to be small, but it **has not been measured on an S24 yet**. Option (C), the MapLibre Native FFI with a HardwareBuffer ring, stays the fallback if S24 traces show the TextureView path is the bottleneck.
* **No readback:** nothing calls `PixelCopy`, `getBitmap()` or `glReadPixels`. The glass draws the *same RenderNode* the map was drawn into, and the AGSL program samples it on the GPU.
* **Invalidation:** a frame from the map invalidates the `TextureView`. Our `BackdropFrameLayout` sees that in `onDescendantInvalidated` and calls `MapBackdrop.onContentInvalidated()`, which calls `invalidateDraw()` on every glass node. So the glass re-renders on the same vsync as the map, and only when the map actually changed. There is no polling and no animation clock.
* **Effect caching:** the `RenderEffect` (and its uniform block) is rebuilt only when the material, size or press state changes. A map pan re-records each glass layer (a handful of display-list ops) but allocates no new effect objects.

## Provider boundaries

| Concern | Interface | 0.1 implementation | Notes |
|---|---|---|---|
| Basemap | `BasemapProvider` | `OpenFreeMapProvider` (OpenMapTiles schema, ODbL data) | A style URL/JSON and an attribution string. A PMTiles/offline or commercial provider would implement the same interface. |
| Search | `SearchProvider` | `PhotonSearch` (komoot Photon, OSM) | Debounced to ≤ ~3 req/s, generic User-Agent, map-centre bias only (never the GPS fix). |
| Imagery (future) | — | none | Look Around and Flyover stay out of this app's main renderer (BM-05/06). |

## Security and privacy posture (BM-07)

* Permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, foreground `ACCESS_COARSE/FINE_LOCATION`, `VIBRATE`. There is no background location, no foreground service and no notification permission.
* The location prompt appears **only** after the user taps the location button. If the permission was granted in an earlier session, the dot appears without a prompt.
* No analytics, ads, crash reporting or remote config. The only network hosts are `tiles.openfreemap.org` (tiles and glyphs) and `photon.komoot.io` (search).
* `allowBackup=false`, and the data-extraction rules exclude everything. Recents and Home/Work live in app-private SharedPreferences.
* No credentials exist in 0.1. Release signing reads optional CI secrets (`BM_KEYSTORE_BASE64`, `BM_KEYSTORE_PASSWORD`, `BM_KEY_ALIAS`, `BM_KEY_PASSWORD`). Without them the release APK is signed with the runner's ephemeral debug key.
* Dependencies: AndroidX core/activity/lifecycle, Compose UI/foundation (no Material) and MapLibre Native. Tests add JUnit, org.json, AndroidX Test and UIAutomator.

## Threading

All MapLibre callbacks (camera, frame finished, style loaded) arrive on the main thread. The search network call runs on `Dispatchers.IO`. No other threads are created by the app.

## Known architectural risks

1. **TextureView frame latency and thermals** on the S24. These must be measured; if needed, compare against option (C).
2. **Multi-parent RenderNode damage tracking.** Correctness is guaranteed by explicit invalidation. If a future hwui version changes damage propagation, the glass could show one frame of lag (never stale content). The instrumented `OpticalGlassTest` checks this.
3. **AGSL compile failures on a vendor driver.** These are caught at runtime: the app falls back to an opaque material and the HUD reports `optical: ERROR`.
