package app.bananamaps.glass

/**
 * AGSL source for the Banana Maps Liquid Glass material.
 *
 * The shader runs as a RenderEffect on a GPU layer whose input (`content`) is the LIVE map
 * texture (MapLibre TextureView → hwui RenderNode → this layer), pre-diffused by a platform
 * blur. Nothing is read back to the CPU.
 *
 * Optical model (see docs/LIQUID_GLASS.md for derivations):
 *
 *  1. Geometry. The outline is a rounded rectangle whose corners are Lamé curves
 *     |x|^n + |y|^n = e^n (n ≈ 2.67, e = 1.28 r). For n > 2 the curvature is zero where the
 *     corner meets the straight edge, so the outline is G2-continuous ("continuous corners").
 *     A signed distance d(p) (negative inside) is evaluated with the matching Lp norm.
 *
 *  2. Surface. The glass is a slab of height H whose rim (width b) is a quarter-circle
 *     profile h(s) = H·sqrt(1 − (1 − s/b)²), s = −d. The surface normal is
 *     N ∝ (h'(s)·∇d, 1).
 *
 *  3. Refraction. A view ray I = (0,0,−1) is refracted with Snell's law (GLSL refract(),
 *     η = 1/n_glass) and travels the remaining slab thickness to the map plane; the map is
 *     sampled where it lands. Per-channel n follows Cauchy's equation n(λ) = A + B/λ²
 *     (BK7-like A = 1.5046, B = 0.0042 µm²) for physically ordered dispersion at the rim.
 *     A mild global magnification adds the lens "zoom" of the flat region.
 *
 *  4. Reflection. Schlick's approximation F = F0 + (1 − F0)(1 − cosθ)^5, F0 = ((1 − n)/(1 + n))²,
 *     mixes in an environment term; a Blinn–Phong lobe plus a thin two-sided rim light
 *     produce the specular edge.
 *
 *  5. Legibility. Luminance is remapped into a band [lo, hi] (adaptive contrast) and tinted,
 *     so foreground glyphs drawn ABOVE this layer keep a guaranteed contrast ratio while the
 *     map stays visible. Foreground text and icons never pass through this shader.
 *
 *  6. Shadow. Outside the outline the same SDF produces a soft offset contact shadow,
 *     so no extra blur pass is needed for elevation.
 */
internal const val LIQUID_GLASS_AGSL = """
uniform shader content;

uniform float2 uOrigin;      // top-left of the glass rect inside this layer (px)
uniform float2 uSize;        // glass rect size (px)
uniform float  uRadius;      // nominal corner radius (px)
uniform float  uLameN;       // superellipse exponent n
uniform float  uLameExtent;  // corner extent multiplier (e = r * extent)
uniform float  uBezel;       // rim width b (px)
uniform float  uDepth;       // slab thickness used for ray travel (px)
uniform float  uIor;         // refractive index of the glass (green)
uniform float  uDispersion;  // 0 = none, 1 = physical Cauchy dispersion
uniform float  uMagnify;     // centre magnification (1 = none)
uniform float4 uTint;        // tint rgb + amount
uniform float2 uLumaBand;    // adaptive-contrast luminance band [lo, hi]
uniform float  uLumaAmount;  // 0..1 how strongly the band is enforced
uniform float  uSaturation;  // vibrancy multiplier
uniform float2 uLight;       // 2D light direction (unit)
uniform float  uSpecular;    // specular strength
uniform float  uRim;         // rim light strength
uniform float  uShadow;      // shadow opacity
uniform float  uShadowRadius;// shadow softness (px)
uniform float2 uShadowOffset;// shadow offset (px)
uniform float  uPress;       // 0..1 interaction state
uniform float2 uTouch;       // touch point in glass coordinates (px)
uniform float  uDark;        // 0 light appearance, 1 dark appearance

const float3 LUMA = float3(0.2126, 0.7152, 0.0722);

float lpLength(float2 v, float n) {
    float2 a = abs(v);
    // Avoid pow(0, n) — normalise by the max component for numerical stability.
    float m = max(a.x, a.y);
    if (m <= 0.0) return 0.0;
    float2 q = a / m;
    return m * pow(pow(q.x, n) + pow(q.y, n), 1.0 / n);
}

// Signed distance (approximate, exact on the straight edges) to a Lamé-cornered rectangle
// centred at the origin with half extents h.
float sdShape(float2 p, float2 h, float r, float n, float ext) {
    float e = min(r * ext, min(h.x, h.y));
    float2 q = abs(p) - h + e;
    return lpLength(max(q, 0.0), n) + min(max(q.x, q.y), 0.0) - e;
}

float2 sdGradient(float2 p, float2 h, float r, float n, float ext) {
    float eps = 0.75;
    float dx = sdShape(p + float2(eps, 0.0), h, r, n, ext) - sdShape(p - float2(eps, 0.0), h, r, n, ext);
    float dy = sdShape(p + float2(0.0, eps), h, r, n, ext) - sdShape(p - float2(0.0, eps), h, r, n, ext);
    float2 g = float2(dx, dy);
    float l = length(g);
    return l > 1e-5 ? g / l : float2(0.0, 0.0);
}

float3 sampleAt(float2 p) {
    return content.eval(p).rgb;
}

half4 main(float2 coord) {
    float2 halfSize = uSize * 0.5;
    float2 centre = uOrigin + halfSize;
    float2 p = coord - centre;

    // Interaction: the material swells slightly under the finger (handled as a scale of
    // the SDF so the outline, the optics and the shadow stay consistent).
    float swell = 1.0 + 0.035 * uPress;
    float2 ps = p / swell;

    float d = sdShape(ps, halfSize, uRadius, uLameN, uLameExtent) * swell;

    // ---- outside: contact shadow only ----------------------------------------------------
    if (d > 0.0) {
        float ds = sdShape((p - uShadowOffset) / swell, halfSize, uRadius, uLameN, uLameExtent) * swell;
        float a = uShadow * (1.0 - smoothstep(-uShadowRadius * 0.25, uShadowRadius, ds));
        // Antialiased transition into the body is handled below for d in (0, 1).
        float edge = clamp(1.0 - d, 0.0, 1.0);
        if (edge <= 0.0) return half4(0.0, 0.0, 0.0, a);
    }

    // ---- surface normal from the rim height profile ------------------------------------------
    float s = max(-d, 0.0);                       // distance inside the outline
    float bez = max(uBezel, 1.0);
    float u = clamp(1.0 - s / bez, 0.0, 0.999);   // 1 at the outline, 0 where the rim ends
    float slope = u / sqrt(1.0 - u * u);          // h'(s)·b  (quarter-circle profile)
    slope = min(slope, 6.0);                      // clamp the grazing limit
    float2 g = sdGradient(ps, halfSize, uRadius, uLameN, uLameExtent);
    float3 N = normalize(float3(g * slope, 1.0));

    // ---- refraction ------------------------------------------------------------------------
    float3 I = float3(0.0, 0.0, -1.0);
    float travel = uDepth * (0.35 + 0.65 * u);    // thicker optical path under the rim

    // Cauchy: n(λ) = A + B/λ²; channel offsets relative to green, scaled by uDispersion.
    float nR = uIor - 0.0040 * uDispersion;
    float nB = uIor + 0.0068 * uDispersion;

    float3 tG = refract(I, N, 1.0 / uIor);
    float3 tR = refract(I, N, 1.0 / nR);
    float3 tB = refract(I, N, 1.0 / nB);

    // Lens magnification of the flat region about the glass centre.
    float2 base = centre + p / uMagnify;

    float2 offG = tG.xy / max(-tG.z, 0.2) * travel;
    float2 offR = tR.xy / max(-tR.z, 0.2) * travel;
    float2 offB = tB.xy / max(-tB.z, 0.2) * travel;

    float3 col;
    col.r = sampleAt(base + offR).r;
    col.g = sampleAt(base + offG).g;
    col.b = sampleAt(base + offB).b;

    // ---- legibility: vibrancy + adaptive luminance band + tint ---------------------------------
    float y = dot(col, LUMA);
    col = clamp(mix(float3(y), col, uSaturation), 0.0, 1.0);
    y = dot(col, LUMA);
    float yt = mix(uLumaBand.x, uLumaBand.y, y);
    float yNew = mix(y, yt, uLumaAmount);
    col = col * (yNew / max(y, 1e-3));
    col = clamp(col, 0.0, 1.0);
    col = mix(col, uTint.rgb, uTint.a);

    // ---- reflection ---------------------------------------------------------------------------
    float cosT = clamp(N.z, 0.0, 1.0);
    float f0 = pow((1.0 - uIor) / (1.0 + uIor), 2.0);
    float fres = f0 + (1.0 - f0) * pow(1.0 - cosT, 5.0);
    float3 env = mix(float3(1.0), float3(0.55, 0.58, 0.62), uDark);
    col = mix(col, env, clamp(fres, 0.0, 1.0) * 0.55);

    float3 L = normalize(float3(uLight, 0.9));
    float3 H = normalize(L + float3(0.0, 0.0, 1.0));
    float spec = pow(max(dot(N, H), 0.0), 48.0) * uSpecular;

    // Two-sided rim light: bright on the edge facing the light and, weaker, on the opposite
    // edge (internal reflection), confined to the outermost ~1.5 px.
    float facing = dot(g, uLight);
    float rimMask = 1.0 - smoothstep(0.0, 1.6, s);
    float rim = rimMask * uRim * (max(facing, 0.0) * 0.9 + max(-facing, 0.0) * 0.45 + 0.18);

    // Touch glow.
    float tg = uPress * 0.10 * exp(-dot(coord - uOrigin - uTouch, coord - uOrigin - uTouch) / (2.0 * 48.0 * 48.0));

    col += float3(spec + rim + tg);
    col = clamp(col, 0.0, 1.0);

    // ---- antialiased outline ----------------------------------------------------------------------
    float alpha = clamp(0.5 - d, 0.0, 1.0);
    if (alpha < 1.0) {
        float ds = sdShape((p - uShadowOffset) / swell, halfSize, uRadius, uLameN, uLameExtent) * swell;
        float sa = uShadow * (1.0 - smoothstep(-uShadowRadius * 0.25, uShadowRadius, ds));
        // Porter-Duff "over" of the glass on top of its shadow, premultiplied.
        float3 pre = col * alpha;
        float outA = alpha + sa * (1.0 - alpha);
        return half4(pre, outA);
    }
    return half4(col, 1.0);
}
"""
