# Cartography: data, style and attribution

## Data and licences

| Asset | Source | Licence / terms | Notes |
|---|---|---|---|
| Vector tiles | OpenFreeMap `planet` (OpenMapTiles schema, z0–14, overzoomed to z20.5) | Data © OpenStreetMap contributors (ODbL); schema © OpenMapTiles | Free, no key, no usage caps published; be a good citizen (no bulk prefetch). |
| Glyphs | OpenFreeMap `Noto Sans Regular/Bold/Italic` | SIL OFL | Apple's map face is not available; Noto is an approximation. |
| POI glyphs, pin, puck, app icon | Drawn in this repo | Original work | Not traced from Apple artwork. |
| Search | Photon (komoot) | Data © OpenStreetMap contributors (ODbL); service fair-use | Debounced; generic User-Agent; no personal data. |

The on-map "© OpenStreetMap" label stays visible above the collapsed sheet, and tapping it opens the sheet's full attribution footer: *© OpenFreeMap © OpenMapTiles © OpenStreetMap contributors / Search © OpenStreetMap contributors, via Photon by komoot*. The label fades with the other floating controls only once the sheet expands, at which point the attribution is visible in the sheet footer instead. Reviewer to confirm this satisfies ODbL "reasonably calculated" attribution.

## Style structure

`MapStyle.build(palette)` generates the style in code from one palette, so light and dark have identical layer structure; `StyleTest` checks this. Layer order, bottom to top:

1. background → urban landuse → landcover (wood, grass, sand, ice, wetland) → parks → pitches, cemeteries, hospitals, schools → airport areas
2. waterways → water → runways
3. buildings (flat to z15.5, then `fill-extrusion` using `render_height`, so they appear in 3D when pitched)
4. tunnels (dashed casings) → road casings (all classes) → road fills (path → service → minor → secondary/tertiary → primary/trunk → motorway) → rail
5. boundaries (state dashed, country solid)
6. labels: water, parks, road names (line placement), POIs (disc + name, rank-gated by zoom), villages/suburbs, towns, cities (bold), states (uppercase, tracked), countries

Drawing all casings first and all fills after them gives clean, Apple-like merged intersections.

## Palette (estimates, pending BM-01 colour-calibrated captures)

| Feature | Light | Dark |
|---|---|---|
| Land | `#F3F1EC` | `#232528` |
| Urban | `#ECEAE5` | `#26292C` |
| Park | `#C8E6B4` | `#213A2A` |
| Water | `#A4D3F4` | `#11263B` |
| Buildings (3D) | `#E7E4DE` | `#3A3C41` |
| Minor road / casing | `#FFFFFF` / `#DAD6CF` | `#3C3F44` / `#2C2E32` |
| Primary/trunk | `#FFF2C4` | `#5A5446` |
| Motorway / casing | `#FFCF6E` / `#E2A748` | `#7B6535` / `#4E4128` |
| Road label | `#5E5E62` on white halo | `#B8BBC0` on `#232528` halo |

Colours were matched by eye to public Apple Maps material. They are **not** sampled from Apple assets, and they are not claimed as Apple's values.

POI categories use Apple-like hues (food orange, shopping yellow, health red, education brown, lodging purple, nature green, culture pink, transit blue, services grey). Each category has a darker or lighter text colour for legibility in light and dark mode.

## Known gaps (for 0.2)

* No terrain or hillshade. The low-zoom appearance is flatter than Apple's.
* No highway shields, transit line colours, or one-way arrows.
* Label typography uses Noto Sans, which has different metrics from Apple's map face.
* Satellite / Hybrid / Transit / Driving map modes are not implemented; the "Map" panel offers Explore only.
* POI coverage and ranking depend on OpenMapTiles' `rank`.
