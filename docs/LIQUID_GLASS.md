# Optical Liquid Glass: implementation notes (BM-04)

This document explains what the glass does, why, and which numbers are estimates. **No parameter here is an Apple constant.** All of them are physically motivated starting points, tuned by eye against Apple's public iOS 26/27 material demos, and they need side-by-side calibration once BM-01 captures exist.

## 1. Pipeline

See `ARCHITECTURE.md § Rendering pipeline`. In short: map → TextureView layer → recorded RenderNode → redrawn inside each glass layer → `RenderEffect.createChainEffect(AGSL, blur)`. Foreground content is drawn after that and is never filtered.

Per glass element and per map frame, the work is: record about 3 display-list ops, run one platform blur on the element's padded bounds, and run one AGSL pass. There is no CPU pixel access.

## 2. Geometry: continuous corners

The outline is a rectangle whose corners are quadrants of a Lamé curve (superellipse):

  |x/e|ⁿ + |y/e|ⁿ = 1,  e = 1.28 r,  n ≈ 2.67

* For n > 2 the curvature is 0 where the corner meets the straight edge, so curvature is continuous along the whole outline (G2). A circular arc jumps from 0 to 1/r at that point, which shows up as a "kink" in a specular highlight that slides along the edge.
* (n, e) are tied together so that the 45° inset matches a circular corner of nominal radius r:
  √2·e·(1 − 2^(−1/n)) = (√2 − 1)·r. This gives n ≈ 2.67 for e = 1.28 r. `GeometryTest` checks both properties.
* The same constants drive the Compose clip path (`continuousRectPath`) and the shader's signed distance function. The SDF uses the matching Lₙ norm: `d(p) = ‖max(q,0)‖ₙ + min(max(qx,qy),0) − e`, with q = |p| − h + e. It is exact on straight edges and a close approximation in the corners. That is enough for normals and antialiasing.

## 3. Surface and refraction

* **Height profile.** Inside the outline, at depth s = −d, the rim of width b has a quarter-circle profile h(s) = H·√(1 − (1 − s/b)²). The interior beyond the rim is flat. The surface normal is N ∝ (h′(s)·∇d, 1). The slope is clamped at 6 to avoid the vertical tangent at s = 0.
* **Refraction.** The view ray I = (0, 0, −1) is refracted with Snell's law, `refract(I, N, 1/n)`. It then travels a path proportional to the local thickness down to the map plane, and the map is sampled at `p/M + T.xy/|T.z|·travel`.
  * Under the rim the transmitted ray tilts toward the interior, as in a plano-convex lens. Content near the edge is therefore compressed and bent, which makes straight roads visibly curve as they cross the lens edge. This is the BM-04 acceptance behaviour.
  * In the flat region only the magnification M applies (1.06 for controls, 1.0 for the sheet).
* **Dispersion.** The red/green/blue channels use slightly different refractive indices from Cauchy's equation n(λ) = A + B/λ² with crown-glass-like A = 1.5046 and B = 0.0042 µm². That gives n(650 nm) ≈ 1.5145, n(550 nm) ≈ 1.5185 and n(450 nm) ≈ 1.5253. The shader applies the resulting offsets around `uIor`, which produces correctly ordered colour fringes only where the rim is steep.

## 4. Reflection and highlights

* **Fresnel:** Schlick's approximation, F = F₀ + (1 − F₀)(1 − cos θ)⁵ with F₀ = ((1 − n)/(1 + n))² ≈ 0.043 for n = 1.52. With the eye straight above, cos θ = N_z, so reflection rises toward the rim. The reflected term is a neutral environment colour (white in light mode, grey in dark mode).
* **Specular:** a Blinn–Phong lobe (exponent 48) with the key light from the upper left. A two-sided rim light inside the outermost ~1.6 px gives the bright edge on the lit side and a dimmer one on the opposite side, like light bouncing inside the slab.

## 5. Legibility: adaptive contrast

Apple's material keeps glyphs legible over any background. Here the glass remaps the refracted backdrop's relative luminance Y into a band [lo, hi] (partially, by `lumaAmount`), preserving chroma. It then boosts saturation (vibrancy) and applies a tint:

| Material | Band | Amount | Effect |
|---|---|---|---|
| Light controls | [0.74, 1.00] | 0.60 | Effective background Y ≳ 0.68 for black-ish glyphs |
| Dark controls | [0.04, 0.30] | 0.70 | Effective background Y ≲ 0.33 for white glyphs |
| Light sheet | [0.82, 1.00] | 0.80 | Text-heavy content; blur 22 dp, tint 0.48 → 0.90 as it expands |

WCAG contrast is (L₁ + 0.05)/(L₂ + 0.05). For the light control with Y_bg ≥ 0.66 and glyph #1C1C1E (Y ≈ 0.012), the ratio is ≥ 11:1 in the worst case. This analysis covers the luminance remap only. Highlights add brightness, which only helps dark glyphs. The secondary-label colours still need on-device verification.

## 6. Shadow

Outside the outline the same SDF, offset downward, gives a soft contact shadow: α = k·(1 − smoothstep(−R/4, R, d_offset)). The edge is composited with Porter–Duff "over" in premultiplied alpha, so no extra blur pass is needed for elevation.

## 7. Interaction

Pressing a glass control drives `uPress` through an under-damped spring (response 0.30 s, ζ = 0.62). The SDF is scaled by 1 + 0.035·press, so the outline, optics and shadow swell together. A Gaussian glow (σ = 48 px) appears at the touch point, and the glyph scales by up to 6%. When the sheet expands, its tint opacity follows the medium → large progress. Material changes are therefore continuous rather than switched.

## 8. Fallbacks and accessibility

* API < 33 (no `RuntimeShader`), an AGSL compile failure, or the user turning off **Map ▸ Optical Liquid Glass** all lead to an opaque fallback material with the same shape. This doubles as a reduced-transparency mode. The HUD and the options panel report which path is active.
* The fallback is never presented as Liquid Glass parity.

## 9. Validation

* `OpticalGlassTest` (instrumented, runs in CI on an API 34 emulator):
  1. The AGSL program compiles and every uniform exists.
  2. A stripe pattern seen through an exaggerated lens (M = 1.5) has a spatial frequency 1.3–1.7× lower than outside it, so the content is refracted and not just blurred.
  3. After the pattern moves 10 px and the backdrop is invalidated, the refracted image moves 15 ± 3 px and the unrefracted image 10 ± 2 px, so the glass follows live content and is not a stale snapshot.
* The **physical S24 acceptance test** (pan a road under the controls, drag the sheet over roads, check sharp text and visible attribution) can only be done on the device. See `TESTING.md`.

## 10. Open questions for calibration

* **Refraction sign at the rim.** Apple's demos suggest background content from *outside* the shape bending into the rim, which is stronger than a plano-convex lens. The current model is a physical convex slab. If BM-01 recordings show outward sampling, flip the rim term or add a meniscus profile.
* **Blur radius, tint and saturation per material and appearance.** These need side-by-side frames against BM-01.
* **Specular response to device tilt.** iOS shifts highlights with motion. This is not implemented; a rotation-vector sensor with a low-pass filter would be a cheap addition.
