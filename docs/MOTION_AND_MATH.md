# Motion, gestures and geodesy: models and parameters

Every constant here is an **estimate** chosen from public material or common practice. Each needs re-fitting against BM-01 frame-by-frame captures (60 fps, release → settle). Unit tests in `app/src/test` check the mathematics, not the tuning.

## Damped springs

Unit-mass oscillator x″ + c·x′ + k·x = 0, parameterised as SwiftUI does publicly:

* ω₀ = 2π / response, k = ω₀², c = 2ζω₀ (ζ = damping fraction)
* Compose's `spring(dampingRatio = ζ, stiffness = k)` integrates the same ODE, so the parameterisation carries over exactly.
* `springDisplacement` gives the closed-form solution for the under-damped, critically damped and over-damped cases. `PhysicsTest` checks the initial conditions and that the solution satisfies the ODE (residual by central differences).
* Settle time: the envelope e^(−ζω₀t) falls below ε at t = ln(1/ε)/(ζω₀).

| Use | response | ζ | k | Settle (ε = 10⁻³) |
|---|---|---|---|---|
| Sheet detent | 0.42 s | 0.86 | 223.8 | ≈ 0.54 s |
| Glass press | 0.30 s | 0.62 | 438.6 | ≈ 0.53 s |
| Fades | 0.30 s | 1.00 | 438.6 | ≈ 0.33 s |

The sheet spring starts at the finger's release velocity, so both position and velocity are continuous at hand-off (C¹). The eye notices this.

## Momentum projection

On release, the destination is where a decelerating flick would stop. With per-millisecond velocity retention r, the distance is the geometric series v·(1 ms)·r/(1 − r) (WWDC 2018, "Designing Fluid Interfaces"). The sheet uses r = 0.995, picks the detent nearest the projected point, and never skips more than one detent per flick (`selectDetent`).

## Rubber band

Beyond the first and last detent the sheet follows f(x) = (1 − 1/(x·c/d + 1))·d with c = 0.55 and d = 0.3 × screen height. It is monotone, starts at slope c and approaches d asymptotically. c = 0.55 is the widely used community estimate of UIKit's feel, not an Apple value.

## Cross-fades

Control visibility uses Hermite smoothstep 3t² − 2t³ over the sheet's collapsed → medium progress (window 0.15–0.75), so opacity and its derivative are continuous at both ends. Controls also scale 0.92 → 1.0 around their top-right anchor.

## Map gestures

MapLibre handles pan, pinch, rotate and tilt natively, with velocity-based fling and exponential decay. The fling base time (220 ms) and threshold (900 px/s) are tuned to feel closer to UIScrollView's normal deceleration. **This is unverified** and needs side-by-side recordings.

## Camera flights

Search results use `animateCamera`, which MapLibre interpolates along the van Wijk & Nuij (2003) zoom-pan path for long moves. That path minimises perceived travel and keeps optical-flow velocity roughly constant across zoom levels. The duration is 1.1 s, an estimate.

## Geodesy

* Display: Web Mercator (EPSG:3857) through MapLibre. Positions are WGS-84 throughout, and no datum conversions are needed for OSM/Photon data.
* Distances: haversine on the IUGG mean sphere, R₁ = 6 371 008.8 m. It is numerically stable for short distances, and its error against the WGS-84 ellipsoid is under 0.5%, which is enough for "2.3 km" labels. Vincenty or Karney would be the upgrade for routing-grade distances.
* Coordinates on the place card use degrees–minutes–seconds with hemisphere letters.
* Road widths scale as w(z) = w₀·1.5^(z−z₀) between stops. That is a damped version of the ground scale 2^z, which keeps roads legible at low zoom without becoming over-wide at street level.

## Sensor fusion (location)

0.1 uses MapLibre's LocationComponent with Android's `LocationManager` (no Google Play Services). It provides fix smoothing (animated interpolation between fixes), an accuracy circle in metres, and compass heading from the rotation-vector sensor.

Planned for 0.3 (navigation): a constant-velocity Kalman filter in a local ENU frame over GNSS fixes with reported accuracy as measurement noise, then map matching. It is not needed for a browse-only 0.1.

## Frame statistics

`FrameStats` keeps a 600-sample ring buffer and reports nearest-rank percentiles x[⌈p·n⌉ − 1]. Two streams are recorded:

* **UI:** `FrameMetrics.TOTAL_DURATION`, covering input to GPU issue for the app window, including glass compositing.
* **Map:** MapLibre's per-frame rendering time on the GL thread.

The HUD shows both against the active budget, 1000 / refresh rate.
