# Visual fidelity assessment: 0.1.0

This is an honest self-assessment written before any physical-device comparison. Scores are 1–5 against the shipping iOS 27 Apple Maps experience. They are a **developer estimate**, not a measurement, and should be redone side by side once BM-01 captures exist.

| Area | Score | What is there | What is missing / wrong |
|---|---|---|---|
| Overall layout | 3 | Full-bleed map, top-right floating control capsule, floating bottom search card, three-detent sheet, compass on rotation, 3D toggle at street zoom | Exact offsets, sizes and corner radii are unmeasured. The sheet at large is flush rather than concentric with the S24's display corners. |
| Liquid Glass | 3 | Real GPU refraction of the live map, continuous corners, Fresnel, rim light, dispersion, adaptive contrast, contact shadow, press swell | Tuning is by eye. Rim refraction direction is unconfirmed (see LIQUID_GLASS §10). No motion-driven highlight. Morphing between glass shapes (e.g. button → menu) is not implemented. |
| Typography | 2–3 | Inter at the HIG type ramp, tightened tracking | Inter is not SF Pro: wider glyphs and a different "a"/"g"/digit shape. Dynamic Type is not mapped to Android font scale beyond sp. |
| Iconography | 2–3 | Original stroke-consistent glyphs on a 24-unit grid | Weights and optical sizes differ from the SF Symbols reference. Shapes are deliberately not traced. |
| Cartography | 2–3 | Apple-like warm land, blue water, yellow motorways, white streets, merged casings, coloured POI discs, 3D buildings when pitched | No hillshade or terrain, no shields, Noto labels. Label density and priorities differ. Colours are estimates. |
| Location puck | 3–4 | Blue dot, white ring, layered shadow, accuracy halo, heading beam, follow/heading modes | No pulsing "acquiring" state, no stale-fix grey animation tuning. |
| Sheet motion | 3 | Finger-locked drag, momentum projection, velocity-continuous spring, rubber band, nested scroll | Spring constants unfitted. Keyboard-show choreography is not synchronised with the sheet expansion. |
| Map gestures | 3 | MapLibre native pan/zoom/rotate/tilt with fling | Deceleration curves differ from MapKit. Double-tap zoom animation timing is not tuned. |
| Search | 2–3 | Live typeahead, results, place card, recents, Home/Work | No categories, suggestions, Guides or rich place cards. Ranking is Photon's. |
| Light/dark | 3–4 | Full style and material sets for both, switchable at runtime | Dark palette is tuned by eye. |

## Things that will look "not Apple" on first launch

1. Fonts: Inter versus SF.
2. Label placement and density on the map.
3. The search sheet's content at the medium detent (Apple shows richer suggestions).
4. Android's status bar and navigation gesture bar.
5. With location denied, the app opens on San Francisco rather than the user's region.

## Next calibration steps

1. BM-01 captures: measure control insets and sizes, sheet detents and corner radius, and type baselines relative to safe areas.
2. Fit spring response and damping from release → settle frame counts.
3. Sample map colours from colour-managed captures (light and dark), and convert from Display P3 to sRGB where needed.
4. Compare glass rim refraction frame by frame with Apple's iOS 27 material demo.
