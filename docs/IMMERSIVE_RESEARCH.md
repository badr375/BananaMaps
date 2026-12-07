# Immersive imagery (Look Around, Flyover-style tours): status and constraints

0.1 contains **no immersive imagery**. This note records the technical direction so the main architecture leaves room for it. It summarises BM-05 and BM-06 and does not decide them. All research lives in those issues.

## Look Around (BM-05)

* The only genuine source is Apple's MapKit JS `LookAround` and Apple's own Maps surfaces. The Apple Developer Program License Agreement (Attachment 6, cited in BM-05) restricts building a substitute map service and showing Apple data on non-Apple maps. **No embedding, extraction or token setup is done in this repository** without the owner's written clearance after a terms review.
* A permitted path to try first is an external handoff: open Apple's documented unified map URL for a place (`maps.apple.com/look-around?...`) in the user's browser. Android browser behaviour is untested and is the owner's first S24 test in BM-05. If it works, a "View in Apple Maps" handoff button would be a later, separate feature.
* Alternative imagery (for example Mapillary, CC BY-SA) can only appear under its own name and attribution, never labelled "Look Around".

## Photorealistic aerial tours (BM-06)

* Candidates: Google's native Android 3D Maps SDK, Google Photorealistic 3D Tiles (via Cesium or another 3D Tiles renderer), and CesiumJS. All Google options need an API key and a billing account. **None are enabled**; activating them needs the owner's approval because of the pricing listed in BM-06.
* Architecture: a separate `immersive` renderer module with its own surface, never mixed into the MapLibre view (Google's terms restrict mixing with non-Google maps). The main app would hand over a camera state (lat, lon, heading, pitch, altitude) and get one back on exit.
* Camera tours should use Catmull–Rom or centripetal splines over keyframes, with quaternion SLERP/SQUAD for orientation (no gimbal lock, constant angular velocity). Speed should follow arc length with an ease-in/out profile so the apparent ground speed is constant. Level of detail is driven by screen-space error (the 3D Tiles geometric-error metric).
* Anything built this way is described as a "3D tour", never as Apple Flyover.

## Why 0.1 does not attempt either

Both depend on terms or billing decisions, and neither blocks a convincing first APK. The rendering split (MapLibre 2D/2.5D map in this app, any photorealistic renderer isolated) is already reflected in the provider boundaries.
