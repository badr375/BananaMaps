# Banana Maps — Project charter and roadmap

## Objective
Independent, unofficial Android mapping app targeting Samsung Galaxy S24 and the shipping iOS 27 Apple Maps experience. Visual authenticity over originality; real map data, optical Liquid Glass, faithful layouts, icon geometry, typography, gestures, motion, cartography, search and navigation. Worldwide scope; Moroccan imagery coverage is not a gating requirement. Live traffic is low priority. Look Around and photorealistic Flyover-like exploration are core requirements.

## Team
- Owner: decisions, approvals and S24 testing.
- Youness: research, project management and issue tracking; no application source edits.
- Claude Design: evidence-based visual prototypes.
- Claude Code: isolated technical spikes, implementation, testing and CI.
- ChatGPT: architecture, code and security review.

## Phase 0: research and technical feasibility
- [BM-01 — Reference audit](https://github.com/badr375/BananaMaps/issues/1)
- [BM-02 — Interactive prototypes](https://github.com/badr375/BananaMaps/issues/2)
- [BM-03 — Map rendering architecture](https://github.com/badr375/BananaMaps/issues/3)
- [BM-04 — Optical Liquid Glass](https://github.com/badr375/BananaMaps/issues/4)
- [BM-05 — Genuine Look Around](https://github.com/badr375/BananaMaps/issues/5)
- [BM-06 — Photorealistic aerial exploration](https://github.com/badr375/BananaMaps/issues/6)
- [BM-07 — Architecture, CI and security](https://github.com/badr375/BananaMaps/issues/7)

## Proposed release gates
- 0.1: working real map, home UI and optical glass; S24 tests.
- 0.2: reference-matched search, place cards, map modes, light/dark, motion.
- 0.3: routing, GPS and navigation.
- 0.4: street-level imagery and aerial tours, subject to early feasibility.
- 1.0: accessibility, privacy, battery, visual fidelity, licensing and real-device validation.

## Constraints
No paid services without owner approval. No secrets in Git, root, ads or unnecessary tracking. Use licensed or independently recreated assets, not Apple's proprietary fonts, icons or imagery outside permitted terms. Provider selection is provisional. Genuine Look Around Android compatibility and provider usage rights require validation; do not imply genuine Apple Flyover is accessible through a public Android API. Target 120 Hz but benchmark frame pacing and thermal performance. Keep independent from NovaTV, NovaBoard and KENZ. Use feature branches/PRs for application development, and require Phase 0 review before full implementation.

## Starting references
- https://developer.apple.com/design/human-interface-guidelines/
- https://developer.apple.com/documentation/mapkitjs
- https://developer.android.com/develop/ui/views/graphics/agsl/using-agsl
- https://maplibre.org/
- https://developers.google.com/maps/documentation/tile/3d-tiles
- https://cesium.com/platform/cesiumjs/
