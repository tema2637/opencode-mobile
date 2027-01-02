package ai.opencode.core.ui

/**
 * AGSL sources for the [AppearanceBackdrop] variants. Each is drawn over the style's bloom layers
 * in the draw area's local pixels: additively on dark themes, as a multiply over the canvas and
 * blooms on light themes. Geometry is normalised to a 411-unit short side so previews and tablets
 * keep the same composition, while line widths are floored to whole pixels.
 *
 * Uniforms: uRes = width px, height px, px per dp, phase (0..1); uColA, uColB, uColC = primary,
 * secondary and tertiary inks; uColD = hot core (dark) or deep ink (light); uParams = strength
 * (0..1), light (0 dark, 1 light), light gain, mode.
 */
internal object OpenCodeBackdropShaders {
    fun source(backdrop: AppearanceBackdrop): String = PRELUDE + when (backdrop) {
        AppearanceBackdrop.Ribbons -> RIBBONS
        AppearanceBackdrop.Veil -> VEIL
        AppearanceBackdrop.Ripples -> RIPPLES
        AppearanceBackdrop.Halo -> HALO
        AppearanceBackdrop.Borealis -> BOREALIS
        AppearanceBackdrop.Bloom -> BLOOM
        AppearanceBackdrop.Nebula -> NEBULA
        AppearanceBackdrop.Tide -> TIDE
        AppearanceBackdrop.Caustics -> CAUSTICS
        AppearanceBackdrop.Prism -> PRISM
        AppearanceBackdrop.Bokeh -> BOKEH
        AppearanceBackdrop.Facets -> FACETS
        AppearanceBackdrop.Shards -> SHARDS
        AppearanceBackdrop.Flutes -> FLUTES
        AppearanceBackdrop.Lens -> LENS
        AppearanceBackdrop.Frost -> FROST
        AppearanceBackdrop.Trace -> TRACE
        AppearanceBackdrop.Rain -> RAIN
        AppearanceBackdrop.Circuit -> CIRCUIT
        AppearanceBackdrop.Radar -> RADAR
        AppearanceBackdrop.Scope -> SCOPE
        AppearanceBackdrop.Scan -> SCAN
        AppearanceBackdrop.Baud -> BAUD
        AppearanceBackdrop.Prompt -> PROMPT
        AppearanceBackdrop.Fibers -> FIBERS
        AppearanceBackdrop.Grid -> GRID
        AppearanceBackdrop.Tunnel -> TUNNEL
        AppearanceBackdrop.Bolt -> BOLT
        AppearanceBackdrop.Vortex -> VORTEX
        AppearanceBackdrop.Hex -> HEX
        AppearanceBackdrop.Beam -> BEAM
        AppearanceBackdrop.Pulse -> PULSE
        AppearanceBackdrop.Cascade, AppearanceBackdrop.Binary, AppearanceBackdrop.Jade, AppearanceBackdrop.Drizzle -> DIGITAL_RAIN
        AppearanceBackdrop.Graphite, AppearanceBackdrop.Silver, AppearanceBackdrop.Chrome, AppearanceBackdrop.Onyx -> METAL
        AppearanceBackdrop.Vellum, AppearanceBackdrop.Atlas, AppearanceBackdrop.Ink, AppearanceBackdrop.Blueprint -> PAPER
        AppearanceBackdrop.Stardust, AppearanceBackdrop.Meteors, AppearanceBackdrop.Galaxy, AppearanceBackdrop.Orbit -> STARS
        AppearanceBackdrop.Carbon, AppearanceBackdrop.Grooves, AppearanceBackdrop.Foil, AppearanceBackdrop.Seam -> METAL
        AppearanceBackdrop.Dots, AppearanceBackdrop.Folds, AppearanceBackdrop.Linen, AppearanceBackdrop.Marble -> PAPER
        AppearanceBackdrop.Eclipse, AppearanceBackdrop.Comet, AppearanceBackdrop.Pulsar, AppearanceBackdrop.Horizon -> STARS
    } + EPILOGUE

    private const val PRELUDE = """
uniform float4 uRes;
uniform float4 uColA;
uniform float4 uColB;
uniform float4 uColC;
uniform float4 uColD;
uniform float4 uParams;

const float TAU = 6.28318530718;

float lineCov(float d, float halfW, float aa) {
  return 1.0 - smoothstep(halfW - aa, halfW + aa, abs(d));
}

float gauss(float x, float w) {
  float t = x / w;
  return exp(-t * t);
}

float3 vivid(float3 c, float s) {
  float l = dot(c, float3(0.299, 0.587, 0.114));
  return clamp(mix(float3(l), c, s), 0.0, 1.0);
}

float hash11(float n) {
  return fract(sin(n * 127.1 + 3.7) * 43758.5453);
}

float hash21(float2 p) {
  return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453);
}

float2 hash22(float2 p) {
  return float2(fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453),
                fract(sin(dot(p, float2(269.5, 183.3))) * 24634.6345));
}

float edgeMask(float x, float y, float darkCenter, float lightCenter) {
  float ux = x - 0.5;
  float uy = y - 0.5;
  float edge = max(smoothstep(0.16, 0.5, abs(ux)) * 0.55, smoothstep(0.14, 0.52, abs(uy)));
  float center = mix(darkCenter, lightCenter, step(0.5, uParams.y));
  return mix(center, 1.0, clamp(edge, 0.0, 1.0));
}
"""

    private const val EPILOGUE = """
half4 main(float2 fragCoord) {
  float3 emis = backdrop(fragCoord) * uParams.x;
  if (uParams.y > 0.5) {
    float peak = max(emis.r, max(emis.g, emis.b));
    float3 hue = emis / max(peak, 1e-4);
    float sat = max(hue.r, max(hue.g, hue.b)) - min(hue.r, min(hue.g, hue.b));
    float3 ink = hue * mix(0.20, 0.80, clamp(sat * 1.8, 0.0, 1.0));
    float a = clamp(peak * uParams.z, 0.0, mix(0.86, 0.62, step(0.5, uParams.y)));
    float3 mult = mix(float3(1.0), ink, a);
    return half4(half3(clamp(mult, 0.0, 1.0)), 1.0);
  }
  return half4(half3(clamp(emis, 0.0, 1.0)), 1.0);
}
"""

    private const val RIBBONS = """
float3 ribbon(float x, float y, float h, float hOverW, float base,
              float a1, float k1, float a2, float k2, float ph, float t, float dir,
              float glowW, float bandW, float strandSp, float coreHalf, float aaW,
              float3 cA, float3 cB, float3 cC, float3 cD, float tilt) {
  float th1 = x * k1 + ph + dir * t;
  float th2 = x * k2 - 2.0 * dir * t + ph * 1.7;
  float curve = base + a1 * sin(th1) + a2 * sin(th2);
  float dydx = (a1 * k1 * cos(th1) + a2 * k2 * cos(th2)) * hOverW;
  float dd = (y - curve) * h / sqrt(1.0 + dydx * dydx);
  float m = 0.5 + 0.5 * sin(x * (k1 * 0.83) + ph + dir * t);
  float m2 = 0.5 + 0.5 * sin(x * (k2 * 0.37) - dir * t + ph * 2.3);
  float3 col = mix(mix(cA, cB, m), cC, m2 * 0.55);
  float core = lineCov(dd, coreHalf, aaW);
  float glow = exp(-dd * dd / (2.0 * glowW * glowW)) * 0.45 + exp(-abs(dd) / (glowW * 0.28)) * 0.24;
  float sd = dd + tilt * sin(x * 5.0 + ph * 3.0 + dd * 0.06);
  float strands = 0.5 + 0.5 * cos(sd * TAU / strandSp);
  strands = strands * strands * strands;
  strands = strands * strands * strands;
  float band = exp(-dd * dd / (2.0 * bandW * bandW));
  float env = 0.45 + 0.55 * (0.5 + 0.5 * sin(x * (k1 * 1.2) + ph * 2.0 + dir * t));
  float lum = core * 0.80 + glow + strands * band * env * 0.75;
  return col * lum + cD * (core * core) * 0.55;
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float hOverW = h / w;
  float coreHalf = max(0.55, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = vivid(uColA.rgb, 1.45);
  float3 cB = vivid(uColB.rgb, 1.45);
  float3 cC = vivid(uColC.rgb, 1.45);
  float3 cD = uColD.rgb;

  float3 rgb = float3(0.0);

  rgb += ribbon(x, y, h, hOverW, 0.20, 0.085, 5.2, 0.030, 11.3, 0.4, t, 1.0, 22.0, 15.0, 2.3,
                coreHalf, aaW, cA, cB, cC, cD, 1.6);
  rgb += ribbon(x, y, h, hOverW, 0.74, 0.095, 4.1, 0.034, 9.1, 2.1, t, -1.0, 26.0, 19.0, 2.6,
                coreHalf, aaW, cB, cA, cC, cD, -1.5);
  rgb += ribbon(x, y, h, hOverW, 0.47, 0.120, 3.3, 0.040, 7.7, 4.0, t, 1.0, 30.0, 22.0, 3.0,
                coreHalf, aaW, cC, cA, cB, cD, 1.7) * 0.78;

  {
    float cellSize = 19.0;
    float2 sp = p / cellSize;
    float2 cell = floor(sp);
    float2 f = fract(sp) - 0.5;
    float hsh = fract(sin(dot(cell, float2(127.1, 311.7))) * 43758.5453);
    float hsh2 = fract(sin(dot(cell, float2(269.5, 183.3))) * 24634.6345);
    float2 off = (float2(fract(hsh * 17.3), fract(hsh2 * 23.7)) - 0.5) * 0.55;
    float r = length(f - off);
    float sreach = max(0.065, 1.1 * uPerPx / cellSize);
    float star = 1.0 - smoothstep(0.15 * sreach, sreach, r);
    float tw = 0.55 + 0.45 * sin(t * (1.0 + floor(hsh2 * 3.0)) + hsh * TAU);
    float present = step(0.88, hsh);
    float topMask = smoothstep(0.55, 0.05, y);
    rgb += mix(cD, cB, hsh2) * star * tw * present * topMask * 0.7;
  }

  rgb *= edgeMask(x, y, 0.30, 0.16);
  return rgb;
}
"""

    private const val VEIL = """
float veil(float x, float y, float t, float ph, float cx, float width, float freq,
           float hemBase, float hemAmp, float k1, float k2, float drift) {
  float cxNow = cx + drift * sin(t * 1.0 + ph);
  float warp = 0.055 * sin(y * 5.0 + ph + t) + 0.022 * sin(y * 11.0 - t + ph * 2.0);
  float u = x + warp;
  float du = (u - cxNow) / width;
  float band = exp(-du * du * 2.4);
  if (band < 0.001) return 0.0;
  float hem = hemBase + hemAmp * sin((u - cxNow) * k1 + ph + t * 0.0)
              + hemAmp * 0.45 * sin((u - cxNow) * k2 - t + ph * 1.7);
  float above = hem - y;
  float fall = exp(-max(above, 0.0) * 7.5) * smoothstep(-0.035, 0.01, above);
  float ray1 = 0.5 + 0.5 * sin((u - cxNow) * freq + 2.4 * sin(y * 8.0 + ph - t) + ph * 3.0);
  float ray2 = 0.5 + 0.5 * sin((u - cxNow) * freq * 0.47 - 1.7 * t + ph);
  float ray = pow(ray1, 3.0) * 0.72 + pow(ray2, 2.0) * 0.34;
  float hemLine = exp(-above * above / (2.0 * 0.018 * 0.018));
  return band * (fall * (0.20 + ray) * 1.05 + hemLine * (0.30 + ray * 0.85) * 0.85);
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;

  float3 cA = vivid(uColA.rgb, 1.45);
  float3 cB = vivid(uColB.rgb, 1.45);
  float3 cC = vivid(uColC.rgb, 1.45);
  float3 cD = uColD.rgb;

  float v1 = veil(x, y, t, 0.3, 0.36, 0.30, 62.0, 0.42, 0.075, 5.5, 11.0, 0.10);
  float v2 = veil(x, y, t, 2.2, 0.70, 0.24, 78.0, 0.28, 0.060, 4.2, 8.7, -0.08);
  float v3 = veil(x, y, t, 4.4, 0.52, 0.46, 44.0, 0.74, 0.050, 3.4, 7.1, 0.13);

  float3 col1 = mix(cA, cB, 0.5 + 0.5 * sin(x * 3.1 + t + 0.4));
  col1 = mix(col1, cC, 0.35 + 0.35 * sin(x * 5.7 - t + 1.3));
  float3 col2 = mix(cC, cA, 0.5 + 0.5 * sin(x * 4.3 - t + 2.2));
  float3 col3 = mix(cB, cC, 0.5 + 0.5 * sin(x * 2.6 + t + 4.0));

  float3 rgb = col1 * v1 * 1.15 + col2 * v2 * 0.85 + col3 * v3 * 0.42;
  float hot = (v1 + v2) * (v1 + v2);
  rgb += cD * hot * 0.16;

  rgb *= edgeMask(x, y, 0.26, 0.14);
  return rgb;
}
"""

    private const val RIPPLES = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;

  float3 cA = vivid(uColA.rgb, 1.45);
  float3 cB = vivid(uColB.rgb, 1.45);
  float3 cC = vivid(uColC.rgb, 1.45);
  float3 cD = uColD.rgb;

  float2 q = p / 411.0;
  float2 s1 = float2(0.16 + 0.05 * cos(t), 0.82 + 0.04 * sin(t));
  float2 s2 = float2(0.86 + 0.04 * sin(t + 1.6), 0.20 + 0.05 * cos(t + 0.7));
  float2 s3 = float2(0.52 + 0.06 * sin(t + 3.1), 0.50 + 0.05 * cos(t + 2.0));
  float f1 = length(q - s1) * 9.5 - 2.0 * t;
  float f2 = length(q - s2) * 8.0 + 3.0 * t + 1.3;
  float f3 = length(q - s3) * 6.5 - 1.0 * t + 2.7;
  float F = f1 + f2 * 0.75 + f3 * 0.45;

  float K = 3.2;
  float c0 = cos(F * K);
  float line = pow(max(c0, 0.0), 14.0);
  float wide = pow(max(c0, 0.0), 4.0);
  float cR = cos((F + 0.06) * K);
  float fringeR = pow(max(cR, 0.0), 14.0);
  float cBl = cos((F - 0.06) * K);
  float fringeB = pow(max(cBl, 0.0), 14.0);

  float hue = 0.5 + 0.5 * sin(F * 0.55 + t);
  float hue2 = 0.5 + 0.5 * sin(F * 0.9 - t + 1.2);
  float3 col = mix(mix(cA, cB, hue), cC, hue2 * 0.5);
  float energy = 0.35 + 0.65 * (0.5 + 0.5 * sin(f1 * 0.7 - f2 * 0.5 + 0.8));
  float3 rgb = col * (line * 0.66 + wide * 0.070) * energy;
  rgb += cA * fringeR * 0.24 * energy + cB * fringeB * 0.24 * energy;
  rgb += cD * line * line * 0.30;

  rgb *= edgeMask(x, y, 0.28, 0.15);
  return rgb;
}
"""

    private const val HALO = """
float orbit(float2 p, float2 center, float rx, float ry, float rot, float t, float ph,
            float thick, float trail) {
  float cs = cos(rot);
  float sn = sin(rot);
  float2 q = p - center;
  q = float2(q.x * cs + q.y * sn, -q.x * sn + q.y * cs);
  q /= float2(rx, ry);
  float r = max(length(q), 1e-4);
  float ring = gauss(r - 1.0, thick);
  float2 dir = q / r;
  float ang = t * 1.0 + ph;
  float head = dot(dir, float2(cos(ang), sin(ang)));
  float comet = pow(max(0.5 + 0.5 * head, 0.0), trail);
  return ring * (0.20 + 1.05 * comet);
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float minSide = min(w, h);

  float3 cA = vivid(uColA.rgb, 1.45);
  float3 cB = vivid(uColB.rgb, 1.45);
  float3 cC = vivid(uColC.rgb, 1.45);
  float3 cD = uColD.rgb;

  float2 center = float2(w * 0.64, h * 0.32);
  float o1 = orbit(p, center, minSide * 0.42, minSide * 0.17, -0.55, t, 0.2, 0.055, 5.0);
  float o2 = orbit(p, center, minSide * 0.56, minSide * 0.23, 0.50, t, 2.4, 0.048, 6.0);
  float o3 = orbit(p, center, minSide * 0.31, minSide * 0.31, 0.0, t, 4.1, 0.040, 4.0);
  float o4 = orbit(p, center, minSide * 0.72, minSide * 0.27, -0.18, -t, 1.1, 0.040, 7.0);

  float rGlow = length(p - center) / minSide;
  float glow = exp(-rGlow * rGlow / (2.0 * 0.26 * 0.26)) * 0.24;

  float3 rgb = (cA * o1 * 1.0 + cB * o2 * 0.85 + cC * o3 * 0.70 + mix(cB, cC, 0.5) * o4 * 0.55) * 1.35;
  rgb += cD * (o1 * o1 + o2 * o2 * 0.8 + o3 * o3 * 0.6) * 0.34;
  rgb += mix(cA, cC, 0.4) * glow;

  rgb *= edgeMask(x, y, 0.34, 0.18);
  return rgb;
}
"""

    private const val CAUSTICS = """
float field(float2 q, float t) {
  float f = 0.0;
  f += sin(q.x * 5.1 + q.y * 2.3 + t);
  f += sin(q.x * -3.1 + q.y * 5.6 - t + 1.1);
  f += 0.80 * sin(q.x * 4.2 - q.y * 4.4 + 2.0 * t + 2.3);
  f += 0.55 * sin(q.x * 7.3 + q.y * 1.2 - 2.0 * t + 0.4);
  float2 c1 = float2(0.55 + 0.16 * cos(t + 0.4), 0.52 + 0.16 * sin(t + 0.4));
  float2 c2 = float2(0.95 + 0.14 * cos(t + 2.6), 0.25 + 0.14 * sin(t + 2.6));
  float r1 = length(q - c1);
  float r2 = length(q - c2);
  f += 0.62 * sin(r1 * 7.5 - 2.0 * t);
  f += 0.52 * sin(r2 * 9.0 + t + 0.9);
  return f;
}

float field2(float2 q, float t) {
  float f = 0.0;
  f += sin(q.x * 9.7 - q.y * 4.1 + 2.0 * t + 0.7);
  f += sin(q.x * 5.3 + q.y * 8.6 - t + 2.1);
  float2 c3 = float2(0.72 + 0.12 * cos(t + 4.0), 0.68 + 0.12 * sin(t + 4.0));
  f += 0.7 * sin(length(q - c3) * 11.0 - t);
  return f;
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float2 q = p / 411.0;

  float3 cA = vivid(uColA.rgb, 1.4);
  float3 cB = vivid(uColB.rgb, 1.4);
  float3 cC = vivid(uColC.rgb, 1.4);
  float3 cD = uColD.rgb;

  float F = field(q, t);
  float F2 = field2(q, t);
  float K = 4.0;
  float c0 = cos(F * K);
  float a0 = pow(max(c0, 0.0), 34.0);
  float aWide = pow(max(c0, 0.0), 10.0);
  float aR = pow(max(cos((F + 0.045) * K), 0.0), 34.0);
  float aB2 = pow(max(cos((F - 0.045) * K), 0.0), 34.0);

  float K2 = 5.0;
  float b0 = pow(max(cos(F2 * K2), 0.0), 30.0);

  float hue = 0.5 + 0.5 * sin(F * 0.9 + t);
  float hue2 = 0.5 + 0.5 * sin(F * 1.4 - t + 1.7);
  float3 col = mix(mix(cA, cB, hue), cC, hue2 * 0.45);
  float3 col2 = mix(cB, cC, 0.5 + 0.5 * sin(F2 * 1.1 + t));

  float3 rgb = float3(0.0);
  rgb += col * aWide * 0.085;
  rgb += col * a0 * 0.62 + cD * a0 * a0 * 0.32;
  rgb += cA * aR * 0.42 + cB * aB2 * 0.42;
  rgb += col2 * b0 * 0.30;

  float diag = x * 0.72 + y * 0.28;
  float pos = 0.42 + 0.16 * sin(t + 0.8);
  float sheen = gauss(diag - pos, 0.16);
  rgb += cD * sheen * 0.022;
  float glint = gauss(diag - pos - 0.055, 0.028);
  rgb += mix(cD, cB, 0.5) * glint * 0.030;

  rgb *= edgeMask(x, y, 0.30, 0.16);
  return rgb;
}
"""

    private const val PRISM = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;

  float3 cA = vivid(uColA.rgb, 1.45);
  float3 cB = vivid(uColB.rgb, 1.45);
  float3 cC = vivid(uColC.rgb, 1.45);
  float3 cD = uColD.rgb;

  float2 apex = float2(-0.04 + 0.02 * sin(t + 0.5), 0.52 + 0.06 * sin(t + 1.3));
  float2 d = float2(x, y) - apex;
  float dist = length(d);
  float ang = d.y / max(d.x, 0.03);
  float sway = 0.06 * sin(t + 0.7);
  float s = ang - sway;

  float b1 = gauss(s + 0.34 + 0.05 * sin(t + 0.4), 0.115);
  float b2 = gauss(s - 0.02 + 0.04 * sin(t + 2.0), 0.150);
  float b3 = gauss(s - 0.36 + 0.04 * sin(t + 3.4), 0.100);
  float b4 = gauss(s - 0.62 + 0.05 * sin(t + 4.9), 0.075);

  float fall = exp(-dist * 1.15) * smoothstep(0.0, 0.10, d.x);
  float stri = 0.80 + 0.20 * sin(s * 46.0 + 1.5 * sin(t * 1.0) + 0.6);
  float3 rgb = float3(0.0);
  rgb += mix(cA, cC, 0.25) * b1 * 0.55;
  rgb += mix(cB, cA, 0.5 + 0.5 * sin(s * 9.0 + t)) * b2 * 0.62;
  rgb += mix(cC, cB, 0.35) * b3 * 0.50;
  rgb += mix(cA, cB, 0.5) * b4 * 0.34;
  rgb *= stri * fall;

  float edge1 = gauss(s + 0.34 + 0.05 * sin(t + 0.4) + 0.125, 0.018);
  float edge2 = gauss(s - 0.02 + 0.04 * sin(t + 2.0) - 0.165, 0.020);
  float edge3 = gauss(s - 0.36 + 0.04 * sin(t + 3.4) - 0.112, 0.016);
  rgb += cD * (edge1 + edge2 * 0.8 + edge3 * 0.7) * 0.30 * fall;

  rgb += mix(cA, cB, 0.5 + 0.5 * sin(t * 1.0 + 0.4)) * exp(-dist * 5.5) * 0.55;

  float sheen = gauss(y - 0.5 * x - 0.1, 0.20) * 0.018;
  rgb += cD * sheen;

  rgb *= edgeMask(x, y, 0.24, 0.13) * 1.35;
  return rgb;
}
"""

    private const val BOKEH = """
float3 bokehLayer(float2 p, float cellSize, float seed, float t, float uPerPx,
                  float3 cA, float3 cB, float3 cC, float3 cD) {
  float2 g = p / cellSize;
  float2 id = floor(g);
  float2 f = fract(g) - 0.5;
  float2 h = hash22(id + seed);
  float2 c0 = (h - 0.5) * 0.52;
  c0 += 0.07 * float2(sin(t * 1.0 + h.x * TAU), cos(t * 1.0 + h.y * TAU));
  float rSeed = hash21(id * 1.7 + 4.2 + seed);
  float rad = mix(0.15, 0.34, rSeed);
  float2 d = f - c0;
  float r = length(d) / rad;
  float present = step(0.38, hash21(id * 2.3 + seed + 7.0));
  float disc = 1.0 - smoothstep(0.84, 1.0, r);
  float rim = gauss(r - 0.88, 0.10);
  float innerGlow = exp(-r * r * 2.2) * 0.10;
  float2 hc = hash22(id * 1.91 + seed + 13.7);
  float3 col = mix(mix(cA, cB, hc.x), cC, hc.y * 0.55);
  float lum = disc * 0.20 + rim * 0.62 + innerGlow;
  return (col * lum + cD * rim * 0.16) * present;
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;

  float3 cA = vivid(uColA.rgb, 1.4);
  float3 cB = vivid(uColB.rgb, 1.4);
  float3 cC = vivid(uColC.rgb, 1.4);
  float3 cD = uColD.rgb;

  float3 rgb = float3(0.0);
  rgb += bokehLayer(p, 104.0, 3.1, t, uPerPx, cA, cB, cC, cD) * 0.52;
  rgb += bokehLayer(p + float2(23.0, 37.0), 66.0, 17.4, -t, uPerPx, cB, cC, cA, cD) * 0.78;
  rgb += bokehLayer(p + float2(51.0, 9.0), 44.0, 31.7, t, uPerPx, cC, cA, cB, cD) * 0.34;

  rgb *= edgeMask(x, y, 0.26, 0.14);
  return rgb;
}
"""

    private const val FACETS = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;

  float3 cA = vivid(uColA.rgb, 1.4);
  float3 cB = vivid(uColB.rgb, 1.4);
  float3 cC = vivid(uColC.rgb, 1.4);
  float3 cD = uColD.rgb;

  float cell = 86.0;
  float2 g = p / cell;
  float2 ip = floor(g);
  float2 fp = fract(g);
  float d1 = 1e4;
  float d2 = 1e4;
  float2 v1 = float2(0.0);
  float2 id1 = float2(0.0);
  for (int j = -1; j <= 1; j++) {
    for (int i = -1; i <= 1; i++) {
      float2 off = float2(float(i), float(j));
      float2 cid = ip + off;
      float2 hh = hash22(cid + 11.3);
      float2 center = off + 0.5 + (hh - 0.5) * 0.86;
      center += 0.055 * float2(sin(t + hh.x * TAU), cos(t + hh.y * TAU));
      float2 diff = fp - center;
      float dd = dot(diff, diff);
      if (dd < d1) {
        d2 = d1;
        d1 = dd;
        v1 = diff;
        id1 = cid;
      } else if (dd < d2) {
        d2 = dd;
      }
    }
  }
  float edge = sqrt(max(d2, 0.0)) - sqrt(max(d1, 0.0));
  float edgeW = max(0.012, 1.1 * uPerPx / cell);
  float seam = 1.0 - smoothstep(0.0, edgeW, edge);
  float seamGlow = exp(-edge / (edgeW * 4.5));

  float2 hc = hash22(id1 * 1.7 + 4.1);
  float3 col = mix(mix(cA, cB, hc.x), cC, hc.y * 0.6);
  float2 ldir = float2(0.62, 0.78);
  float grad = 0.5 + 0.5 * dot(v1 * 2.2, ldir);
  float fill = 0.030 + 0.085 * clamp(grad, 0.0, 1.0);
  float flash = pow(0.5 + 0.5 * sin(hc.x * 19.0 + hc.y * 7.0 + t), 5.0);
  float3 rgb = col * (fill + flash * 0.05);
  rgb += col * seam * 0.58 + mix(col, cD, 0.5) * seamGlow * 0.16;
  rgb += cD * seam * seam * 0.26;

  rgb *= edgeMask(x, y, 0.26, 0.14);
  return rgb;
}
"""

    private const val TRACE = """
float trace(float x, float y, float h, float w, float baseY, float amp, float ph, float t, float dir,
            float coreHalf, float aaW) {
  float env = 0.5 + 0.5 * sin(x * (TAU * 1.6) + ph - dir * 2.0 * t);
  env = env * env;
  env = env * env;
  float a1 = 0.62; float f1 = 27.0;
  float a2 = 0.30; float f2 = 59.0;
  float a3 = 0.16; float f3 = 113.0;
  float th1 = x * f1 + ph * 3.0 + dir * 2.0 * t;
  float th2 = x * f2 - dir * 3.0 * t + ph * 1.7;
  float th3 = x * f3 + dir * 5.0 * t + ph * 2.3 + 1.1;
  float wave = a1 * sin(th1) + a2 * sin(th2) + a3 * sin(th3);
  float dw = a1 * f1 * cos(th1) + a2 * f2 * cos(th2) + a3 * f3 * cos(th3);
  float yOff = env * amp * wave;
  float dydx = env * amp * dw / w;
  float dd = (y - baseY) * h - yOff;
  dd = dd / sqrt(1.0 + dydx * dydx);
  float core = lineCov(dd, coreHalf, aaW);
  float glow = exp(-dd * dd / (2.0 * 4.6 * 4.6)) * 0.42 + exp(-abs(dd) / 13.0) * 0.12;
  float energy = 0.26 + 0.95 * env;
  return core * energy + glow * (0.35 + 0.85 * env);
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.62, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 accent = uColA.rgb;
  float l = dot(accent, float3(0.299, 0.587, 0.114));
  float3 c = mix(float3(l), accent, 1.5);
  float3 col = clamp(mix(float3(l), c, 0.75), 0.0, 1.0);
  if (uParams.y > 0.5) {
    col = clamp(mix(float3(l), accent, 1.15), 0.0, 1.0);
  }
  float3 hot = uColD.rgb;

  float3 rgb = float3(0.0);
  float lum0 = trace(x, y, h, w, 0.16, 0.055 * h, 0.4, t, 1.0, coreHalf, aaW);
  float lum1 = trace(x, y, h, w, 0.44, 0.075 * h, 2.3, t, -1.0, coreHalf, aaW);
  float lum2 = trace(x, y, h, w, 0.70, 0.060 * h, 4.1, t, 1.0, coreHalf, aaW);
  float lum3 = trace(x, y, h, w, 0.88, 0.035 * h, 5.2, t, -1.0, coreHalf, aaW);

  float gain = 1.45;
  rgb += col * (lum0 + lum1 * 1.1 + lum2 * 0.9 + lum3 * 0.75) * gain;
  rgb += hot * (lum1 * lum1 * 0.20 + lum0 * lum0 * 0.10) * gain;

  float gy = abs(fract(p.y / 28.0) - 0.5) * 28.0;
  float hline = 1.0 - smoothstep(0.0, 1.1, gy);
  float gx = abs(fract(p.x / 28.0) - 0.5) * 28.0;
  float vline = 1.0 - smoothstep(0.0, 1.1, gx);
  rgb += col * (hline + vline) * 0.030;

  float scan = 0.5 + 0.5 * cos(p.y * TAU / 3.2);
  scan = scan * scan;
  scan = scan * scan;
  scan = scan * scan;
  rgb *= 0.80 + 0.20 * scan;
  rgb += col * scan * 0.022;

  rgb *= edgeMask(x, y, 0.34, 0.18);
  return rgb;
}
"""

    private const val RAIN = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float ph = uRes.w;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;

  float3 accent = uColA.rgb;
  float l = dot(accent, float3(0.299, 0.587, 0.114));
  float3 col = clamp(mix(float3(l), accent, 1.35), 0.0, 1.0);
  if (uParams.y > 0.5) {
    col = clamp(mix(float3(l), accent, 1.15), 0.0, 1.0);
  }
  float3 hot = uColD.rgb;

  float colW = 15.0;
  float cellH = 17.0;
  float colId = floor(p.x / colW);
  float fx = fract(p.x / colW);
  float hc = hash11(colId * 1.73 + 3.1);
  float speed = 1.0 + floor(hc * 3.0);
  float off = hash11(colId * 2.91 + 7.7);
  float headY = fract(off + ph * speed);
  float yTop = headY * (h / cellH) * cellH;
  float dy = yTop - p.y;
  float active = step(0.22, hc);
  float trail = 0.0;
  if (dy > 0.0) {
    trail = exp(-dy / 62.0) * smoothstep(0.0, 6.0, dy);
  }
  float headGlow = exp(-max(dy, 0.0) * max(dy, 0.0) / (2.0 * 9.0 * 9.0)) * step(-4.0, dy);
  float row = floor(p.y / cellH);
  float fy = fract(p.y / cellH);
  float2 g = floor(float2(fx * 3.0, fy * 3.6));
  float bit = step(0.52, hash21(float2(colId * 3.0 + g.x + row * 7.0, g.y + row * 13.0 + colId)));
  float inGlyph = step(0.14, fx) * step(fx, 0.86) * step(0.12, fy) * step(fy, 0.84);
  float glyph = bit * inGlyph;
  float rowFlicker = 0.55 + 0.45 * hash21(float2(colId, row));
  float lum = glyph * (trail * 1.15 * rowFlicker + headGlow * 0.45);
  float3 rgb = col * lum * active;
  rgb += hot * glyph * headGlow * active * 0.65;
  rgb *= smoothstep(1.0, 0.94, y) * smoothstep(0.0, 0.03, y);

  rgb *= edgeMask(x, y, 0.22, 0.12);
  return rgb;
}
"""

    // Each column makes a whole number of passes per loop. Wrap the tail across the seam.
    private const val DIGITAL_RAIN = """
float3 stream(float2 p, float height, float cell, float seed) {
  float mode = uParams.w;
  float2 q = p / float2(cell, cell * 1.35);
  float2 id = floor(q);
  float2 g = fract(q) - 0.5;
  float r = hash11(id.x + seed);
  float start = hash11(id.x * 3.1 + seed + 71.0);
  float speed = mode == 3.0 ? 1.0 : 1.0 + floor(r * 3.0);
  float d = fract(start + speed * uRes.w - p.y / height) * height;
  float fade = exp(-d / (cell * (mode == 3.0 ? 3.0 : 7.5)));
  float hot = gauss(d, cell * 0.85);
  float glyph;
  float noise = hash21(id + seed);
  if (mode == 1.0) {
    float zero = lineCov(length(g * float2(1.45, 1.0)) - 0.29, 0.047, 0.035);
    float one = lineCov(g.x, 0.061, 0.034) * (1.0 - smoothstep(0.29, 0.35, abs(g.y)));
    glyph = mix(zero, one, step(0.5, noise));
  } else if (mode == 3.0) {
    glyph = gauss(g.x, 0.065) * (1.0 - smoothstep(0.28, 0.46, abs(g.y)));
  } else {
    float2 pixel = (g + 0.5) * float2(5.0, 7.0);
    float bit = step(0.48, hash21(id * 11.0 + floor(pixel) + seed));
    glyph = bit * step(abs(g.x), 0.30) * step(abs(g.y), 0.36);
  }
  float3 ink = mix(uColA.rgb, uColB.rgb, r * 0.76);
  if (mode == 2.0) ink = mix(float3(0.05, 0.94, 0.47), uColC.rgb, 0.18 * r);
  float shine = gauss(g.x, 0.26) * (0.06 * fade + 0.15 * hot);
  return ink * (glyph * fade * (0.38 + 0.32 * noise) + shine) + uColD.rgb * glyph * hot * 0.40;
}

float3 backdrop(float2 fragCoord) {
  float2 uv = fragCoord / uRes.xy;
  float scale = 411.0 / min(uRes.x, uRes.y);
  float2 p = fragCoord * scale;
  float h = uRes.y * scale;
  if (uParams.w == 3.0) p.x += p.y * 0.19;
  float3 rgb = stream(p, h, uParams.w == 1.0 ? 14.0 : 12.0, 2.7);
  if (uParams.w == 0.0) rgb += stream(p, h, 7.0, 41.6) * 0.32;
  float ends = smoothstep(0.0, 0.075, min(uv.y, 1.0 - uv.y));
  return rgb * ends * edgeMask(uv.x, uv.y, 0.20, 0.14);
}
"""

    private const val METAL = """
float3 backdrop(float2 fragCoord) {
  float2 uv = fragCoord / uRes.xy;
  float2 p = fragCoord * (411.0 / min(uRes.x, uRes.y));
  float t = TAU * uRes.w;
  float mode = uParams.w;
  float2 q = float2(p.x * 0.866 + p.y * 0.5, p.y * 0.866 - p.x * 0.5);
  float sheen = gauss(q.x / 660.0 - 0.64 + 0.8 * cos(t), 0.14);
  float v = 0.0;
  if (mode == 1.0) {
    float arc = length(p - float2(-180.0, 140.0 + 28.0 * cos(t))) - 535.0;
    v = gauss(arc, 34.0) * 0.13 + gauss(arc, 1.1) * 0.4 + gauss(arc + 10.0, 0.75) * 0.2;
  } else if (mode == 2.0) {
    float2 c1 = float2(120.0 + 40.0 * cos(t), 180.0 + 30.0 * sin(t));
    float2 c2 = float2(330.0 - 30.0 * sin(t), 620.0 + 40.0 * cos(t));
    float w = cos(length(p - c1) * 0.075 - 2.0 * t) + cos(length(p - c2) * 0.06 - 2.0 * t);
    v = pow(clamp(0.5 + 0.25 * w, 0.0, 1.0), 6.0) * 0.32;
  } else if (mode == 3.0) {
    float2 g = p / 64.0;
    float2 cell = floor(g);
    float d1 = 9.0;
    float d2 = 9.0;
    float shade = 0.0;
    for (int j = -1; j <= 1; j++) {
      for (int i = -1; i <= 1; i++) {
        float2 n = cell + float2(float(i), float(j));
        float d = length(g - n - hash22(n));
        if (d < d1) {
          d2 = d1;
          d1 = d;
          shade = hash21(n);
        } else if (d < d2) {
          d2 = d;
        }
      }
    }
    v = lineCov((d2 - d1) * 64.0, 0.7, 0.8) * 0.24 + shade * 0.045 * (0.5 + sheen);
  } else if (mode == 4.0) {
    float2 weave = cos(q * 0.27);
    v = (0.5 + 0.5 * weave.x * weave.y) * (0.08 + 0.10 * sheen);
  } else if (mode == 5.0) {
    float r = length(p - float2(60.0, 120.0));
    v = gauss(sin(r * 0.22), 0.23) * (0.065 + 0.12 * sheen);
  } else if (mode == 6.0) {
    v = 0.15 * pow(abs(sin(q.x * 0.028 + sin(q.y * 0.019 + t))), 5.0);
  } else if (mode == 7.0) {
    float d = abs(q.y - 120.0 - 24.0 * cos(t));
    v = 0.27 * gauss(d, 1.2) + 0.12 * gauss(d, 22.0) + 0.14 * gauss(d - 9.0, 0.8);
  } else {
    float row = floor(q.y * 0.9);
    float streak = hash11(row) * (0.55 + 0.45 * hash11(floor(q.x / 52.0) + row * 3.1));
    v = streak * 0.05 * (0.6 + 1.6 * sheen);
  }
  v += sheen * 0.05;
  return mix(float3(0.80, 0.88, 1.0), uColA.rgb, 0.18) * v * edgeMask(uv.x, uv.y, 0.26, 0.34);
}
"""

    private const val PAPER = """
float3 backdrop(float2 fragCoord) {
  float2 uv = fragCoord / uRes.xy;
  float scale = 411.0 / min(uRes.x, uRes.y);
  float2 p = fragCoord * scale;
  float2 size = uRes.xy * scale;
  float t = TAU * uRes.w;
  float mode = uParams.w;
  float3 ink = mix(float3(0.98, 0.63, 0.30), uColA.rgb, 0.4);
  float light = 0.75 + 0.6 * gauss(uv.x + uv.y * 0.45 - 0.72 + 0.9 * cos(t), 0.3);
  float v = hash21(floor(p * float2(0.5, 2.0))) * 0.05 + hash21(fragCoord) * 0.035;
  if (mode == 1.0) {
    float ridge = p.y + sin(p.x * 0.023 + sin(t) * 0.25) * 30.0 + 45.0 * cos((p.x + p.y) * 0.014);
    v += 0.16 * lineCov(fract(ridge / 17.0) - 0.5, 0.025, 0.022);
  } else if (mode == 2.0) {
    for (int i = 0; i < 6; i++) {
      float fi = float(i);
      float2 c = hash22(float2(fi, 7.0)) * size + 14.0 * float2(cos(t + fi), sin(t + fi * 1.7));
      float r = 46.0 + 40.0 * hash11(fi * 3.3);
      float d = length(p - c);
      v += 0.13 * gauss(d, r) + 0.22 * lineCov(d - r, 0.7, 0.9);
    }
  } else if (mode == 3.0) {
    ink = mix(float3(0.35, 0.62, 1.0), uColA.rgb, 0.35);
    float2 f = abs(fract(p / 24.0 + 0.5) - 0.5) * 24.0;
    float2 big = abs(fract(p / 96.0 + 0.5) - 0.5) * 96.0;
    v += 0.07 * lineCov(min(f.x, f.y), 0.35, 0.5) + 0.16 * lineCov(min(big.x, big.y), 0.5, 0.6);
    float2 cr = size * float2(0.5 + 0.32 * cos(t), 0.5 + 0.3 * sin(2.0 * t));
    float near = gauss(length(p - cr), 90.0);
    v += 0.22 * (lineCov(p.x - cr.x, 0.5, 0.6) + lineCov(p.y - cr.y, 0.5, 0.6)) * near;
    v += 0.3 * lineCov(length(p - cr) - 14.0, 0.6, 0.7);
  } else if (mode == 4.0) {
    v += 0.28 * gauss(length(fract(p / 19.0) - 0.5), 0.075);
  } else if (mode == 5.0) {
    float fold = fract((p.x + abs(p.y - size.y * 0.34)) / 96.0);
    v += 0.13 * fold * fold;
  } else if (mode == 6.0) {
    v += 0.035 * (2.0 + cos(p.x * 1.45) + sin(p.y * 1.72));
  } else if (mode == 7.0) {
    float vein = p.x * 0.05 + p.y * 0.021 + 2.0 * sin(p.y * 0.025 + 0.5 * cos(t));
    v += 0.14 * gauss(sin(vein + 0.45 * sin(vein * 4.0)), 0.18);
  } else {
    v += 0.16 * lineCov(fract(p.y / 28.0) - 0.5, 0.014, 0.013);
    v += 0.22 * lineCov(p.x - 39.0, 0.5, 0.45);
  }
  return ink * v * light * edgeMask(uv.x, uv.y, 0.43, 0.55);
}
"""

    private const val STARS = """
float3 backdrop(float2 fragCoord) {
  float2 uv = fragCoord / uRes.xy;
  float scale = 411.0 / min(uRes.x, uRes.y);
  float2 p = fragCoord * scale;
  float2 size = uRes.xy * scale;
  float t = TAU * uRes.w;
  float mode = uParams.w;
  float2 q = (p + 3.0 * float2(cos(t), sin(t))) / 23.0;
  float2 star = hash22(floor(q));
  float r = length(fract(q) - 0.12 - star * 0.76) * 23.0;
  float twinkle = 0.68 + 0.32 * sin(t * 3.0 + star.x * TAU);
  float dots = (gauss(r, 0.38 + star.x * 0.76) + 0.10 * gauss(r, 2.7)) * twinkle;
  float3 col = mix(uColD.rgb, float3(0.68, 0.74, 1.0), star.y) * dots;
  if (mode == 1.0) {
    float2 z = float2(p.y - p.x * 1.6, p.x + p.y * 1.6);
    float seed = hash11(floor(z.y / 126.0));
    float tail = fract(seed + 3.0 * uRes.w - z.x / 1200.0) * 1200.0;
    float dist = fract(z.y / 126.0) * 126.0 - 18.0 - 90.0 * seed;
    col += (gauss(dist, 1.5) + 0.16 * gauss(dist, 7.0)) * exp(-tail / 88.0) * uColD.rgb;
  } else if (mode == 2.0) {
    float2 d = p - size * float2(0.7, 0.3);
    float rad = length(d);
    float arm = pow(0.5 + 0.5 * cos(2.0 * atan(d.y, d.x) - log(rad + 8.0) * 3.2 + t), 3.0);
    float3 glow = mix(uColA.rgb, float3(0.62, 0.42, 1.0), 0.5);
    col += glow * (arm * exp(-rad / 170.0) * 0.42 * (0.6 + 0.4 * hash21(floor(p))) + gauss(rad, 16.0) * 0.5);
  } else if (mode == 3.0) {
    float2 c = size * float2(0.5, 0.42);
    float2 d = p - c;
    float3 ring = mix(uColA.rgb, uColB.rgb, 0.4);
    for (int i = 0; i < 3; i++) {
      float fi = float(i);
      float radius = 70.0 + 62.0 * fi;
      col += ring * 0.16 * lineCov(length(float2(d.x, d.y * 2.6)) - radius, 0.6, 0.7);
      float ang = t * (3.0 - fi) + fi * 2.1;
      float2 planet = c + float2(cos(ang) * radius, sin(ang) * radius / 2.6);
      float pd = length(p - planet);
      col += mix(ring, uColD.rgb, 0.5) * (gauss(pd, 3.2 + fi) * 0.9 + gauss(pd, 14.0) * 0.12);
    }
    col += uColD.rgb * gauss(length(d), 9.0) * 0.5;
  } else if (mode == 4.0) {
    float d = length(p - size * float2(0.73, 0.21)) - 103.0;
    col *= smoothstep(-1.0, 1.0, d);
    col += uColA.rgb * (0.35 * gauss(d, 1.8) + 0.24 * gauss(d, 22.0) * step(0.0, d));
  } else if (mode == 5.0) {
    float2 d = p - size * float2(0.38 + 0.3 * cos(t), 0.26 + 0.10 * sin(t));
    col += uColB.rgb * gauss(d.y + d.x * 0.38, 5.0 + abs(d.x) * 0.09) * exp(-abs(d.x) / 86.0) * smoothstep(-5.0, 4.0, d.x) * 0.42;
    col += uColD.rgb * gauss(length(d), 5.0);
  } else if (mode == 6.0) {
    float2 d = p - size * float2(0.27, 0.72);
    float ray = dot(d, float2(cos(t), sin(t)));
    col += uColA.rgb * (gauss(ray, 6.0) * gauss(length(d), 150.0) * 0.32 + gauss(length(d), 18.0) * 0.6);
  } else if (mode == 7.0) {
    float h = length(p - float2(size.x * 0.5, size.y * 0.77 + 600.0 + 12.0 * sin(t))) - 600.0;
    col *= smoothstep(-2.0, 1.0, h);
    col += uColB.rgb * gauss(h, 32.0) * 0.32 + uColD.rgb * gauss(h, 1.6) * 0.45;
  } else {
    float band = uv.y + 0.38 * uv.x - 0.43 + 0.06 * sin(uv.x * 6.0 + 0.3 * cos(t));
    col += mix(uColA.rgb, uColB.rgb, uv.x) * gauss(band, 0.12) * (0.14 + 0.025 * sin(uv.x * 13.0 + t));
  }
  return col * edgeMask(uv.x, uv.y, 0.22, 0.18);
}
"""

    private const val CIRCUIT = """
float2 pcbTrace(float2 p, float base, float segLen, float off, float seed, float stepH,
                float coreHalf, float aaW, float t) {
  float s = p.x / segLen + off;
  float id = floor(s);
  float fx = fract(s);
  float y0 = base + stepH * (hash11(id * 1.31 + seed) - 0.5);
  float y1 = base + stepH * (hash11((id + 1.0) * 1.31 + seed) - 0.5);
  float dH = abs(p.y - y0);
  float xb = (1.0 - fx) * segLen;
  float ylo = min(y0, y1);
  float yhi = max(y0, y1);
  float vy = max(max(ylo - p.y, p.y - yhi), 0.0);
  float dV = length(float2(xb, vy));
  float connect = step(0.01, abs(y1 - y0));
  float d = min(dH, mix(1e4, dV, connect));
  float core = lineCov(d, coreHalf, aaW);
  float glow = exp(-d * d / (2.0 * 5.0 * 5.0)) * 0.30;
  float pid = hash11(id * 2.7 + seed + 5.0);
  float flow = s * 1.3 + (pid - 0.5) * 0.8;
  float p0 = 0.5 + 0.5 * sin(flow * TAU - t * 2.0);
  p0 = p0 * p0;
  p0 = p0 * p0;
  p0 = p0 * p0;
  return float2(core * (0.42 + 0.85 * p0) + glow * (0.40 + 0.8 * p0), p0);
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.60, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 accent = uColA.rgb;
  float l = dot(accent, float3(0.299, 0.587, 0.114));
  float3 col = clamp(mix(float3(l), accent, 1.35), 0.0, 1.0);
  if (uParams.y > 0.5) {
    col = clamp(mix(float3(l), accent, 1.15), 0.0, 1.0);
  }
  float3 hot = uColD.rgb;

  float2 tr0 = pcbTrace(p, h * 0.14, 74.0, 0.15, 1.1, h * 0.075, coreHalf, aaW, t);
  float2 tr1 = pcbTrace(p, h * 0.36, 96.0, 0.62, 4.7, h * 0.085, coreHalf, aaW, t);
  float2 tr2 = pcbTrace(p, h * 0.60, 62.0, 0.31, 9.3, h * 0.070, coreHalf, aaW, t);
  float2 tr3 = pcbTrace(p, h * 0.84, 88.0, 0.84, 14.8, h * 0.080, coreHalf, aaW, t);
  float l0 = tr0.x; float p0 = tr0.y;
  float l1 = tr1.x; float p1 = tr1.y;
  float l2 = tr2.x; float p2 = tr2.y;
  float l3 = tr3.x; float p3 = tr3.y;

  float3 rgb = float3(0.0);
  rgb += col * (l0 * 0.95 + l1 * 1.05 + l2 * 0.85 + l3 * 0.95);
  rgb += hot * (l0 * p0 * 0.9 + l1 * p1 * 1.0 + l2 * p2 * 0.8 + l3 * p3 * 0.9) * 0.55;

  float gy = abs(fract(p.y / 26.0) - 0.5) * 26.0;
  float vx = abs(fract(p.x / 26.0) - 0.5) * 26.0;
  float dots = (1.0 - smoothstep(0.0, 1.4, length(float2(vx, gy)) - 0.0));
  float dotMask = step(0.86, hash21(floor(p / 26.0) + 2.0));
  rgb += col * dots * dotMask * 0.35;

  rgb *= edgeMask(x, y, 0.32, 0.16);
  return rgb;
}
"""

    private const val RADAR = """
float ringAt(float r, float radius, float coreHalf, float aaW, float weight) {
  float rd = abs(r - radius);
  return lineCov(rd, coreHalf, aaW) * weight + exp(-rd * rd / (2.0 * 5.0 * 5.0)) * 0.10;
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.55, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = uColA.rgb;
  float l = dot(cA, float3(0.299, 0.587, 0.114));
  float3 col = clamp(mix(float3(l), cA, 1.35), 0.0, 1.0);
  if (uParams.y > 0.5) {
    col = clamp(mix(float3(l), cA, 1.15), 0.0, 1.0);
  }
  float3 hot = uColD.rgb;

  float2 center = float2(w * 0.70, h * 0.27);
  float2 q = p - center;
  float r = max(length(q), 1e-4);
  float2 dir = q / r;
  float ang = t + 0.6;
  float2 sweepDir = float2(cos(ang), sin(ang));
  float along = dot(dir, sweepDir);
  float across = dir.x * sweepDir.y - dir.y * sweepDir.x;

  float beam = gauss(across, 0.055) * smoothstep(-0.02, 0.08, along);
  float tail = pow(max(0.5 + 0.5 * along, 0.0), 18.0) * 0.35;
  float sweep = (beam + tail) * exp(-r / 190.0);

  float rings = ringAt(r, 46.0, coreHalf, aaW, 0.62)
              + ringAt(r, 92.0, coreHalf, aaW, 0.54)
              + ringAt(r, 138.0, coreHalf, aaW, 0.46)
              + ringAt(r, 184.0, coreHalf, aaW, 0.38);
  float crossH = lineCov(q.y, coreHalf, aaW) * smoothstep(190.0, 150.0, r) * 0.32;
  float crossV = lineCov(q.x, coreHalf, aaW) * smoothstep(190.0, 150.0, r) * 0.32;

  float blips = 0.0;
  {
    float2 b1 = center + float2(70.0, -46.0);
    float2 b2 = center + float2(-96.0, 58.0);
    float2 b3 = center + float2(22.0, 118.0);
    float2 b4 = center + float2(-40.0, -72.0);
    float2 bd1 = normalize(b1 - center);
    float2 bd2 = normalize(b2 - center);
    float2 bd3 = normalize(b3 - center);
    float2 bd4 = normalize(b4 - center);
    float e1 = pow(max(0.5 + 0.5 * dot(bd1, sweepDir), 0.0), 22.0);
    float e2 = pow(max(0.5 + 0.5 * dot(bd2, sweepDir), 0.0), 22.0);
    float e3 = pow(max(0.5 + 0.5 * dot(bd3, sweepDir), 0.0), 22.0);
    float e4 = pow(max(0.5 + 0.5 * dot(bd4, sweepDir), 0.0), 22.0);
    blips += exp(-dot(p - b1, p - b1) / (2.0 * 4.5 * 4.5)) * (0.35 + 1.2 * e1);
    blips += exp(-dot(p - b2, p - b2) / (2.0 * 4.0 * 4.0)) * (0.35 + 1.2 * e2);
    blips += exp(-dot(p - b3, p - b3) / (2.0 * 4.5 * 4.5)) * (0.35 + 1.2 * e3);
    blips += exp(-dot(p - b4, p - b4) / (2.0 * 3.5 * 3.5)) * (0.35 + 1.2 * e4);
  }

  float3 rgb = float3(0.0);
  rgb += col * (rings * 0.95 + crossH + crossV) * 0.72;
  rgb += col * sweep * 0.95;
  rgb += hot * sweep * sweep * 0.25;
  rgb += col * blips * 1.05;
  rgb += hot * blips * blips * 0.35;
  rgb += col * exp(-r * r / (2.0 * 20.0 * 20.0)) * 0.35;

  rgb *= edgeMask(x, y, 0.26, 0.14);
  return rgb;
}
"""

    private const val FIBERS = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.62, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = vivid(uColA.rgb, 1.4);
  float3 cB = vivid(uColB.rgb, 1.4);
  float3 cC = vivid(uColC.rgb, 1.4);
  float3 cD = uColD.rgb;

  float3 rgb = float3(0.0);

  {
    float2 dir = float2(0.438, -0.899);
    float2 nrm = float2(0.899, 0.438);
    float sp = 21.0;
    float va = dot(p, nrm);
    float ua = dot(p, dir);
    float cell = va / sp;
    float id = floor(cell);
    float f = fract(cell) - 0.5;
    float dist = abs(f) * sp;
    float h1 = hash11(id * 1.7 + 0.3);
    float h2 = hash11(id * 3.1 + 5.0);
    float present = 0.25 + 0.75 * smoothstep(0.25, 0.95, h1);
    float ta = ua / 170.0;
    float flow = ta * 3.6 - t * 2.0 + h2 * TAU;
    float pulse = 0.5 + 0.5 * sin(flow);
    pulse = pulse * pulse;
    pulse = pulse * pulse;
    float base = 0.30 + 0.10 * sin(ta * 2.1 + h2 * 9.0 - t);
    float energy = clamp(base + pulse * 1.15, 0.0, 1.4);
    float core = lineCov(dist, coreHalf, aaW);
    float glow = exp(-dist * dist / (2.0 * 3.6 * 3.6)) * 0.50 + exp(-dist / 10.0) * 0.16;
    float3 col = mix(cA, cC, 0.5 + 0.5 * sin(ta * 1.9 + h2 * 7.0));
    float lum = (core + glow * 0.75) * energy * present * 1.05;
    rgb += col * lum + cD * core * (0.18 + 0.55 * pulse) * present;
  }

  {
    float2 dir = float2(0.927, 0.375);
    float2 nrm = float2(-0.375, 0.927);
    float sp = 29.0;
    float vb = dot(p, nrm);
    float ub = dot(p, dir);
    float cell = vb / sp;
    float id = floor(cell);
    float f = fract(cell) - 0.5;
    float dist = abs(f) * sp;
    float h1 = hash11(id * 2.3 + 11.0);
    float h2 = hash11(id * 4.7 + 23.0);
    float present = smoothstep(0.42, 0.95, h1);
    float tb = ub / 190.0;
    float flow = tb * 3.1 + t * 1.5 + h2 * TAU;
    float pulse = 0.5 + 0.5 * sin(flow);
    pulse = pulse * pulse;
    pulse = pulse * pulse;
    pulse = pulse * pulse;
    float base = 0.22 + 0.10 * sin(tb * 2.7 + h2 * 6.0 + t);
    float energy = clamp(base + pulse * 1.2, 0.0, 1.4);
    float core = lineCov(dist, coreHalf * 0.9, aaW);
    float glow = exp(-dist * dist / (2.0 * 4.2 * 4.2)) * 0.45 + exp(-dist / 12.0) * 0.14;
    float3 col = mix(cB, cC, 0.5 + 0.5 * sin(tb * 2.3 + h2 * 5.0));
    float lum = (core + glow * 0.7) * energy * present * 0.95;
    rgb += col * lum + cD * core * (0.14 + 0.50 * pulse) * present;
  }

  {
    float2 dir = float2(0.927, 0.375);
    float2 nrm = float2(-0.375, 0.927);
    float v = dot(p, nrm) / 411.0;
    float u = dot(p, dir) / 411.0;
    float shaft1 = gauss(v - 0.18 - 0.06 * sin(t + 0.6), 0.12);
    float shaft2 = gauss(v + 0.62 + 0.05 * sin(t + 2.1), 0.09);
    float fade = 0.55 + 0.45 * sin(u * 1.3 - t + 1.0);
    rgb += (cA * shaft1 * 0.055 + cB * shaft2 * 0.050) * fade;
  }

  rgb *= edgeMask(x, y, 0.28, 0.14);
  return rgb;
}
"""

    private const val GRID = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float ph = uRes.w;
  float t = ph * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.55, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = vivid(uColA.rgb, 1.42);
  float3 cB = vivid(uColB.rgb, 1.42);
  float3 cC = vivid(uColC.rgb, 1.42);
  float3 cD = uColD.rgb;

  float horizon = 0.58;
  float above = horizon - y;
  float3 rgb = float3(0.0);

  float sunR = 0.16;
  float2 sunC = float2(0.5, horizon - 0.04);
  float2 sd = float2((x - sunC.x) * (w / h), y - sunC.y);
  float sr = length(sd);
  float sunDisc = 1.0 - smoothstep(sunR - 0.006, sunR + 0.002, sr);
  float band = fract((y - sunC.y) * 26.0 + 0.3);
  float slit = smoothstep(0.0, 0.06, band) * smoothstep(0.20, 0.08, band);
  float lower = smoothstep(horizon - 0.10, horizon, y);
  float sunMask = mix(1.0, slit, lower);
  float3 sunCol = mix(cB, cA, clamp((horizon - y) / sunR, 0.0, 1.0));
  sunCol = mix(sunCol, cC, clamp((y - (sunC.y - sunR)) / (sunR * 0.85), 0.0, 1.0) * 0.55);
  rgb += sunCol * sunDisc * sunMask * 0.88;
  rgb += sunCol * exp(-sr * sr / (2.0 * 0.30 * 0.30)) * 0.12 * smoothstep(0.0, 0.12, above);
  rgb += mix(cD, cB, 0.5) * exp(-sr * sr / (2.0 * 0.075 * 0.075)) * 0.22;

  float glowH = gauss(above, 0.035) * (0.35 + 0.65 * gauss(x - 0.5, 0.35));
  rgb += mix(cB, cD, 0.5) * glowH * 0.55 * smoothstep(-0.06, 0.02, above);
  float horizonLine = gauss(above, 0.006);
  rgb += cD * horizonLine * 0.55;

  float sky = smoothstep(0.0, 0.35, above);
  rgb += mix(cA, cC, 0.35) * sky * 0.035 * (0.5 + 0.5 * sin(x * 7.0 + t));

  float dy = max(y - horizon, 0.0);
  if (dy > 0.0) {
    float fog = smoothstep(0.0, 0.07, dy);
    float fogFade = exp(-dy * 1.2) * 0.35 + 0.65;
    float scale = 1.35;
    float wx = (x - 0.5) * scale / dy;
    float gx = abs(fract(wx + 0.5) - 0.5);
    float aaX = max(0.012, 0.9 * uPerPx * scale / (dy * sPx / 411.0) * 0.05);
    float vline = 1.0 - smoothstep(0.0, aaX, gx);
    float wz = 1.0 / dy * 0.55 - ph * 3.0;
    float gz = abs(fract(wz + 0.5) - 0.5);
    float aaZ = max(0.015, 1.2 * uPerPx / (dy * dy * sPx / 411.0) * 0.55);
    float hline = 1.0 - smoothstep(0.0, aaZ, gz);
    float vGlow = exp(-gx * gx / (2.0 * 0.04 * 0.04)) * 0.10;
    float hGlow = exp(-gz * gz / (2.0 * 0.05 * 0.05)) * 0.12;
    float3 colV = mix(cA, cC, 0.30);
    float3 colH = mix(cB, cA, 0.35);
    float fadeX = smoothstep(0.0, 0.10, abs(x - 0.5) + 0.06);
    float floorK = mix(0.58, 1.0, step(0.5, uParams.y));
    rgb += (colV * (vline + vGlow) * 0.64 + colH * (hline + hGlow) * 0.60) * fog * fogFade * fadeX * floorK;
    rgb += cD * (vline * 0.28 + hline * 0.20) * fog * fogFade * 0.5 * floorK;
  }

  rgb *= edgeMask(x, y, 0.24, 0.12);
  return rgb;
}
"""

    private const val TUNNEL = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float ph = uRes.w;
  float t = ph * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.58, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = vivid(uColA.rgb, 1.42);
  float3 cB = vivid(uColB.rgb, 1.42);
  float3 cC = vivid(uColC.rgb, 1.42);
  float3 cD = uColD.rgb;

  float2 center = float2(w * 0.68, h * 0.30);
  float2 q = p - center;
  float r = max(length(q), 1.0);
  float2 dir = q / r;

  float depthK = 150.0;
  float z = depthK / r + ph * 2.0;
  float fz = fract(z);
  float dl = min(fz, 1.0 - fz);
  float dr = dl * r * r / depthK;
  float core = lineCov(dr, coreHalf, aaW);
  float glow = exp(-dr * dr / (2.0 * 5.0 * 5.0)) * 0.32 + exp(-dr / 9.0) * 0.10;

  float ringId = floor(z + 0.5);
  float rh = hash11(ringId * 1.91 + 2.4);
  float hue = 0.5 + 0.5 * sin(dir.x * 2.6 + dir.y * 2.2 + t + ringId * 0.7);
  float3 col = mix(mix(cA, cB, hue), cC, rh * 0.65);
  float pulse = 0.5 + 0.5 * sin(ringId * 1.3 - t * 2.0 + dir.x * 2.0);
  float energy = 0.55 + 0.55 * pulse;

  float depthFade = smoothstep(9.0, 42.0, r) * smoothstep(430.0, 170.0, r);
  float3 rgb = col * (core + glow) * energy * depthFade * 1.15;
  rgb += cD * core * core * depthFade * (0.20 + 0.35 * pulse);

  rgb += mix(cA, cB, 0.5 + 0.5 * sin(t + 0.5)) * exp(-r * r / (2.0 * 26.0 * 26.0)) * 0.42;
  rgb += cD * exp(-r * r / (2.0 * 8.0 * 8.0)) * 0.28;

  float spokes = pow(max(0.0, dir.x * dir.y * 2.0), 2.0);
  rgb += mix(cB, cC, 0.5) * spokes * smoothstep(30.0, 160.0, r) * smoothstep(420.0, 240.0, r) * 0.10;

  rgb *= edgeMask(x, y, 0.24, 0.12);
  return rgb;
}
"""

    private const val BOLT = """
float boltX(float y, float seed, float amp, float freq, float drift, float ph) {
  float v = y * freq + ph * 2.0 + seed;
  float vi = floor(v);
  float vf = fract(v);
  float n1 = mix(hash11(vi * 1.7 + seed), hash11((vi + 1.0) * 1.7 + seed), vf);
  float v2 = y * freq * 2.3 + ph * 3.0 + seed * 1.9;
  float v2i = floor(v2);
  float v2f = fract(v2);
  float n2 = mix(hash11(v2i * 2.3 + 4.1 + seed), hash11((v2i + 1.0) * 2.3 + 4.1 + seed), v2f);
  return 0.5 + drift * (y - 0.5) + amp * ((n1 - 0.5) * 2.0 + (n2 - 0.5) * 0.55);
}

float2 bolt(float x, float y, float seed, float amp, float freq, float drift, float ph, float t,
            float coreHalf, float aaW, float w, float wOverH, float uPerPx) {
  float xb = boltX(y, seed, amp, freq, drift, ph);
  float xb2 = boltX(y + 0.012, seed, amp, freq, drift, ph);
  float slope = (xb2 - xb) / 0.012 * wOverH;
  float dd = abs(x - xb) * w / sqrt(1.0 + slope * slope) * uPerPx;
  float core = lineCov(dd, coreHalf, aaW);
  float glow = exp(-dd * dd / (2.0 * 7.0 * 7.0)) * 0.42 + exp(-abs(dd) / 18.0) * 0.09;
  float flicker = 0.62 + 0.38 * sin(t * 2.0 + seed * 5.0);
  flicker = flicker * flicker;
  float span = smoothstep(0.0, 0.06, y) * smoothstep(1.0, 0.93, y);
  return float2((core + glow * (0.5 + 0.5 * flicker)) * (0.55 + 0.45 * flicker) * span, core);
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float ph = uRes.w;
  float t = ph * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.60, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);
  float wOverH = w / h;

  float3 cA = vivid(uColA.rgb, 1.42);
  float3 cB = vivid(uColB.rgb, 1.42);
  float3 cC = vivid(uColC.rgb, 1.42);
  float3 cD = uColD.rgb;

  float2 k0 = bolt(x, y, 1.3, 0.24, 2.1, -0.18, ph, t, coreHalf, aaW, w, wOverH, uPerPx);
  float2 k1 = bolt(x, y, 5.7, 0.16, 3.4, 0.26, ph * 2.0, t, coreHalf * 0.9, aaW, w, wOverH, uPerPx);
  float2 k2 = bolt(x, y, 9.2, 0.11, 4.6, -0.05, ph * 3.0, t, coreHalf * 0.8, aaW, w, wOverH, uPerPx);
  float b0 = k0.x; float c0 = k0.y;
  float b1 = k1.x; float c1 = k1.y;
  float b2 = k2.x; float c2 = k2.y;

  float3 rgb = float3(0.0);
  rgb += cA * b0 * 1.05 + cB * b1 * 0.80 + cC * b2 * 0.62;
  rgb += cD * (c0 * c0 * 0.95 + c1 * c1 * 0.55 + c2 * c2 * 0.40);
  rgb += mix(cA, cB, 0.5 + 0.5 * sin(y * 4.0 + t)) * (b0 * b0 + b1 * b1 * 0.7) * 0.10;

  rgb *= edgeMask(x, y, 0.22, 0.11);
  return rgb;
}
"""

    private const val BOREALIS = """
float curtain(float u, float v, float base, float a1, float k1, float a2, float k2,
              float ph, float t, float dir, float rate, float freq) {
  float c = base + a1 * sin(u * k1 + ph + dir * t * 0.6) + a2 * sin(u * k2 - dir * t * 0.4 + ph * 1.7);
  float dc = a1 * k1 * cos(u * k1 + ph + dir * t * 0.6) + a2 * k2 * cos(u * k2 - dir * t * 0.4 + ph * 1.7);
  float above = c - v;
  float fall = exp(-max(above, 0.0) * rate) * smoothstep(-0.035, 0.012, above);
  float ray1 = 0.5 + 0.5 * sin(u * freq + 2.6 * sin(v * 5.5 + ph - dir * t) + ph * 2.3);
  float ray2 = 0.5 + 0.5 * sin(u * freq * 0.53 + t * dir * 0.8 + ph);
  float ray = pow(ray1, 3.0) * 0.78 + pow(ray2, 2.0) * 0.30;
  float hem = exp(-above * above / (2.0 * 0.016 * 0.016));
  float env = 0.45 + 0.55 * (0.5 + 0.5 * sin(u * 2.1 + ph * 1.3 + t * 0.3));
  float slope = 1.0 / sqrt(1.0 + dc * dc);
  return (fall * (0.18 + ray) * 0.95 + hem * (0.30 + ray * 0.80) * 0.80) * env * slope;
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;

  float3 cA = vivid(uColA.rgb, 1.45);
  float3 cB = vivid(uColB.rgb, 1.45);
  float3 cC = vivid(uColC.rgb, 1.45);
  float3 cD = uColD.rgb;

  float ang = -0.62;
  float cs = cos(ang);
  float sn = sin(ang);
  float2 q = (p - res.xy * 0.5 * uPerPx) / 411.0;
  float2 r = float2(q.x * cs - q.y * sn, q.x * sn + q.y * cs);
  float u = r.x;
  float v = r.y;

  float b1 = curtain(u, v, -0.34, 0.105, 3.3, 0.045, 7.4, 0.3, t, 1.0, 3.0, 58.0);
  float b2 = curtain(u, v, 0.06, 0.130, 2.5, 0.050, 5.8, 2.1, t, -1.0, 2.6, 46.0);
  float b3 = curtain(u, v, 0.42, 0.085, 4.1, 0.035, 9.2, 4.3, t, 1.0, 3.4, 68.0);

  float3 col1 = mix(cA, cB, 0.5 + 0.5 * sin(u * 2.4 + t * 0.4 + 0.5));
  float3 col2 = mix(cB, cC, 0.5 + 0.5 * sin(u * 3.1 - t * 0.3 + 2.0));
  float3 col3 = mix(cC, cA, 0.5 + 0.5 * sin(u * 2.0 + t * 0.5 + 4.0));

  float3 rgb = col1 * b1 * 0.95 + col2 * b2 * 1.15 + col3 * b3 * 0.72;
  rgb += cD * (b1 * b1 * 0.22 + b2 * b2 * 0.28 + b3 * b3 * 0.16);

  rgb *= edgeMask(x, y, 0.28, 0.15);
  return rgb;
}
"""

    private const val BLOOM = """
float roseRadius(float R, float th, float k, float rot) {
  return R * (0.18 + 0.82 * abs(sin(k * th + rot)));
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.55, 0.75 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = vivid(uColA.rgb, 1.45);
  float3 cB = vivid(uColB.rgb, 1.45);
  float3 cC = vivid(uColC.rgb, 1.45);
  float3 cD = uColD.rgb;

  float2 center = float2(w * 0.60, h * 0.36);
  float2 q = p - center;
  float r = length(q);
  float th = atan(q.y, q.x);

  float rot1 = 0.18 * t + 0.3;
  float rot2 = -0.13 * t + 1.1;
  float rot3 = 0.22 * t + 2.4;

  float R1 = 0.58 * 411.0;
  float R2 = 0.41 * 411.0;
  float R3 = 0.25 * 411.0;
  float f1 = r - roseRadius(R1, th, 2.5, rot1);
  float f2 = r - roseRadius(R2, th, 3.5, rot2);
  float f3 = r - roseRadius(R3, th, 2.0, rot3);

  float l1 = lineCov(f1, coreHalf, aaW);
  float l2 = lineCov(f2, coreHalf, aaW);
  float l3 = lineCov(f3, coreHalf, aaW);
  float g1 = gauss(f1, 9.0);
  float g2 = gauss(f2, 7.0);
  float g3 = gauss(f3, 6.0);

  float wave1 = 0.5 + 0.5 * sin(2.5 * th + rot1);
  float wave2 = 0.5 + 0.5 * sin(3.5 * th + rot2);
  float wave3 = 0.5 + 0.5 * sin(2.0 * th + rot3);
  float3 col1 = mix(cA, cB, 0.35 + 0.65 * wave1);
  float3 col2 = mix(cB, cC, 0.30 + 0.70 * wave2);
  float3 col3 = mix(cC, cA, 0.40 + 0.60 * wave3);

  float inner = smoothstep(0.30 * 411.0, 0.0, r);
  float3 rgb = col1 * (l1 * 0.95 + g1 * 0.16) * 0.95
             + col2 * (l2 * 0.80 + g2 * 0.14) * 0.85
             + col3 * (l3 * 0.85 + g3 * 0.18) * 0.95;
  rgb += cD * (l1 * l1 * 0.34 + l2 * l2 * 0.22 + l3 * l3 * 0.20);
  rgb += mix(cA, cB, 0.5) * inner * inner * 0.36;
  rgb += cD * exp(-r * r / (2.0 * 14.0 * 14.0)) * 0.34;

  // soft aura behind the whole bloom
  rgb += mix(cA, cC, 0.45) * exp(-r * r / (2.0 * 0.42 * 0.42 * 411.0 * 411.0)) * 0.07;

  rgb *= edgeMask(x, y, 0.26, 0.14);
  return rgb;
}
"""

    private const val NEBULA = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float ph = uRes.w;
  float t = ph * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;

  float3 cA = vivid(uColA.rgb, 1.40);
  float3 cB = vivid(uColB.rgb, 1.40);
  float3 cC = vivid(uColC.rgb, 1.40);
  float3 cD = uColD.rgb;

  float3 sA = vivid(uColA.rgb, 1.60);
  float3 sB = vivid(uColB.rgb, 1.60);
  float3 sC = vivid(uColC.rgb, 1.60);

  float2 center = float2(w * 0.60, h * 0.34);
  float2 q = (p - center) / 411.0;
  float2 q2 = q - float2(-0.58, 0.82);
  float env = max(exp(-dot(q, q) / (2.0 * 0.50 * 0.50)),
                  0.70 * exp(-dot(q2, q2) / (2.0 * 0.30 * 0.30)));

  float2 s = q * 1.45;
  float swirl = 0.50 * sin(length(s) * 1.7 - t * 0.3 + 0.5);
  float csw = cos(swirl);
  float ssw = sin(swirl);
  float2 sp = float2(s.x * csw - s.y * ssw, s.x * ssw + s.y * csw);

  float c1 = 0.5 + 0.5 * sin(sp.x * 2.1 + 1.5 * sin(sp.y * 1.7 + t * 0.3) + sp.y * 0.6 + t * 0.4 + 0.6);
  float c2 = 0.5 + 0.5 * sin(sp.y * 2.6 + 1.4 * sin(sp.x * 2.3 - t * 0.3) - t * 0.32 + 2.1);
  float c3 = 0.5 + 0.5 * sin((sp.x + sp.y) * 3.9 + 1.3 * sin((sp.x - sp.y) * 2.7 + t * 0.45) + 1.2);
  float c4 = 0.5 + 0.5 * sin(sp.x * 6.9 - sp.y * 5.3 + 1.7 * sin(sp.x * 2.9 + sp.y * 2.3 - t * 0.4) + 0.3);
  float c5 = 0.5 + 0.5 * sin(sp.x * 11.1 + sp.y * 8.7 + 1.4 * sin(sp.y * 4.3 - sp.x * 3.1 + t * 0.5) + 2.2);
  float cloud = c1 * 0.34 + c2 * 0.26 + c3 * 0.20 + c4 * 0.13 + c5 * 0.07;

  float gas = smoothstep(0.42, 0.78, cloud);
  float lane = smoothstep(0.54, 0.80, c3 * 0.55 + c4 * 0.45);
  float filA = exp(-(cloud - 0.585) * (cloud - 0.585) / (2.0 * 0.024 * 0.024));
  float filB = exp(-(cloud - 0.700) * (cloud - 0.700) / (2.0 * 0.018 * 0.018));

  float h1 = 0.5 + 0.5 * sin(c2 * 6.0 + sp.x * 1.4 + t * 0.3 + 1.0);
  float h2 = 0.5 + 0.5 * sin(c3 * 5.0 - sp.y * 1.1 - t * 0.25 + 2.0);
  float3 col = mix(sA, sB, smoothstep(0.20, 0.80, h1));
  col = mix(col, sC, smoothstep(0.50, 0.95, h2) * 0.80);

  float body = gas * (1.0 - 0.62 * lane);
  float3 rgb = col * (body * 0.40 + body * body * 0.40) * env;
  rgb += mix(sA, sC, 0.5 + 0.4 * sin(sp.y * 2.2 + t * 0.3)) * filA * env * 0.48;
  rgb += mix(sB, sC, 0.5 + 0.4 * sin(sp.x * 2.6 - t * 0.25)) * filB * env * 0.28;
  rgb += cD * (body * body * body * 0.28 + filA * filA * 0.16) * env;

  {
    float cell = 23.0;
    float2 g = p / cell;
    float2 id = floor(g);
    float2 f = fract(g) - 0.5;
    float hh = hash21(id + 3.7);
    float hh2 = hash21(id * 1.7 + 9.1);
    float2 off = (float2(fract(hh * 17.3), fract(hh2 * 23.7)) - 0.5) * 0.6;
    float rr = length(f - off);
    float sreach = max(0.06, 1.1 * uPerPx / cell);
    float star = 1.0 - smoothstep(0.12 * sreach, sreach, rr);
    float tw = 0.55 + 0.45 * sin(t * (1.0 + floor(hh2 * 3.0)) + hh * TAU);
    float present = step(0.86, hh);
    float halo = step(0.985, hh);
    rgb += mix(cD, cB, hh2) * star * tw * present * 0.85 * (0.4 + 0.6 * env);
    rgb += cD * exp(-rr * rr / (2.0 * 0.09 * 0.09)) * halo * 0.9;
  }

  rgb *= edgeMask(x, y, 0.24, 0.13);
  return rgb;
}
"""

    private const val TIDE = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;

  float3 cA = vivid(uColA.rgb, 1.45);
  float3 cB = vivid(uColB.rgb, 1.45);
  float3 cC = vivid(uColC.rgb, 1.45);
  float3 cD = uColD.rgb;

  float wav = 0.062 * sin(x * 5.2 + t * 0.8 + 0.4)
            + 0.032 * sin(x * 9.3 - t * 0.55 + 1.6)
            + 0.015 * sin(x * 16.1 + t * 0.4 + 3.1);
  float dwav = 0.062 * 5.2 * cos(x * 5.2 + t * 0.8 + 0.4)
             + 0.032 * 9.3 * cos(x * 9.3 - t * 0.55 + 1.6)
             + 0.015 * 16.1 * cos(x * 16.1 + t * 0.4 + 3.1);
  float slope = dwav * h / w;
  float twist = 0.014 * sin(y * 7.5 - t * 0.5 + x * 4.0);

  float N = max(9.0, h / 31.0);
  float v = (y - 0.5 - wav + twist) * N;
  float fv = fract(v);
  float dv = min(fv, 1.0 - fv);
  float lineH = (h / N) / sqrt(1.0 + slope * slope);
  float dd = dv * lineH;
  float coreHalf = max(0.55, 0.75 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);
  float core = lineCov(dd, coreHalf, aaW);
  float glowW = lineH * 0.32;
  float glow = exp(-dd * dd / (2.0 * glowW * glowW)) * 0.22;

  float id = floor(v + 0.5);
  float hsh = hash11(id * 1.73 + 2.1);
  float weight = 0.35 + 0.85 * smoothstep(0.30, 0.92, hsh);
  float hue = 0.5 + 0.5 * sin(id * 0.82 + x * 2.6 + t * 0.45);
  float hue2 = 0.5 + 0.5 * sin(id * 1.37 - x * 1.8 - t * 0.35 + 1.3);
  float3 col = mix(mix(cA, cB, hue), cC, hue2 * 0.55);

  float env = smoothstep(0.02, 0.20, y) * smoothstep(0.98, 0.80, y);
  float3 rgb = col * (core + glow) * weight * env;
  rgb += cD * core * core * weight * env * 0.30;
  rgb += mix(cA, cB, 0.5 + 0.5 * sin(x * 3.1 + t * 0.3)) * gauss(y - 0.5 - wav, 0.22) * 0.05 * env;

  rgb *= edgeMask(x, y, 0.28, 0.15);
  return rgb;
}
"""

    private const val SHARDS = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.55, 0.75 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = vivid(uColA.rgb, 1.40);
  float3 cB = vivid(uColB.rgb, 1.40);
  float3 cC = vivid(uColC.rgb, 1.40);
  float3 cD = uColD.rgb;

  float2 wp = p + 15.0 * float2(sin(p.y * 0.021 + 1.3 + 0.35 * sin(t + 0.2)),
                               cos(p.x * 0.018 + 2.1 + 0.30 * sin(t + 1.7)));
  float cell = 88.0;
  float2 g = wp / cell;
  float2 id = floor(g);
  float2 f = fract(g);
  float2 P = f * cell;
  float2 P0 = float2(0.0, 0.0) + (hash22(id + 1.7) - 0.5) * cell * 0.34;
  float2 P1 = float2(cell, 0.0) + (hash22(id + float2(1.0, 0.0) + 1.7) - 0.5) * cell * 0.34;
  float2 P2 = float2(0.0, cell) + (hash22(id + float2(0.0, 1.0) + 1.7) - 0.5) * cell * 0.34;
  float2 P3 = float2(cell, cell) + (hash22(id + float2(1.0, 1.0) + 1.7) - 0.5) * cell * 0.34;

  float2 A = P0;
  float2 B = P1;
  float2 C = P3;
  float kind = 0.0;
  float flip = 0.0;
  if (hash21(id + 5.3) > 0.5) {
    float side = (P2.x - P1.x) * (P.y - P1.y) - (P2.y - P1.y) * (P.x - P1.x);
    if (side > 0.0) {
      A = P0; B = P1; C = P2;
    } else {
      A = P1; B = P3; C = P2;
    }
    flip = step(0.0, side);
    kind = 1.0;
  } else {
    float side = (P3.x - P0.x) * (P.y - P0.y) - (P3.y - P0.y) * (P.x - P0.x);
    if (side < 0.0) {
      A = P0; B = P1; C = P3;
    } else {
      A = P0; B = P3; C = P2;
    }
    flip = step(0.0, side);
    kind = 0.0;
  }

  float d0 = abs((B.x - A.x) * (P.y - A.y) - (B.y - A.y) * (P.x - A.x)) / max(length(B - A), 1e-3);
  float d1 = abs((C.x - B.x) * (P.y - B.y) - (C.y - B.y) * (P.x - B.x)) / max(length(C - B), 1e-3);
  float d2 = abs((A.x - C.x) * (P.y - C.y) - (A.y - C.y) * (P.x - C.x)) / max(length(A - C), 1e-3);
  float dEdge = min(d0, min(d1, d2));

  float seam = lineCov(dEdge, coreHalf, aaW);
  float seamGlow = exp(-dEdge * dEdge / (2.0 * 6.0 * 6.0)) * 0.32 + exp(-dEdge / 12.0) * 0.08;

  float2 hid = id * 1.73 + float2(flip * 3.1 + kind * 1.7, 4.3);
  float hh = hash21(hid);
  float hh2 = hash21(hid * 1.9 + 7.7);
  float3 col = mix(mix(cA, cB, hh), cC, hh2 * 0.55);
  float grad = clamp(0.5 + 1.6 * dot((P - cell * 0.5) / cell, float2(0.62, 0.78)), 0.0, 1.0);
  float flash = pow(0.5 + 0.5 * sin(hh * 21.0 + hh2 * 9.0 + t), 6.0);
  float fill = 0.018 + 0.085 * grad * (0.45 + 0.55 * hh) + flash * 0.045;

  float3 rgb = col * fill;
  rgb += col * seam * (0.42 + 0.30 * hh) + mix(col, cD, 0.5) * seamGlow * 0.45;
  rgb += cD * seam * seam * 0.20;
  rgb += cD * gauss(x * 0.70 + y * 0.30 - (0.32 + 0.10 * sin(t + 0.6)), 0.15) * 0.014;

  rgb *= edgeMask(x, y, 0.26, 0.14);
  return rgb;
}
"""

    private const val FLUTES = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.55, 0.75 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = vivid(uColA.rgb, 1.42);
  float3 cB = vivid(uColB.rgb, 1.42);
  float3 cC = vivid(uColC.rgb, 1.42);
  float3 cD = uColD.rgb;

  float colW = 36.0;
  float cell = p.x / colW;
  float id = floor(cell);
  float fx = fract(cell);
  float u = fx * 2.0 - 1.0;
  float cyl = sqrt(max(1.0 - u * u, 0.0));

  // colour seen through the fluted glass: shifted per flute by its refraction
  float sx = p.x + u * 30.0 + 10.0 * sin(id * 1.7);
  float band = 0.5 + 0.5 * sin(p.y * 0.0118 + sx * 0.0042 + t * 0.45);
  float band2 = 0.5 + 0.5 * sin(p.y * 0.0072 - sx * 0.0055 - t * 0.35 + 1.9);
  float3 tint = mix(mix(cA, cB, band), cC, band2 * 0.58);

  float spec = gauss(u + 0.32, 0.10) + 0.45 * gauss(u - 0.50, 0.065);
  float groove = 1.0 - smoothstep(0.0, 0.10, cyl);
  float seamD = min(fx, 1.0 - fx) * colW;
  float seamLine = lineCov(seamD, coreHalf, aaW);
  float seamGlow = exp(-seamD * seamD / (2.0 * 5.0 * 5.0)) * 0.32;
  float lift = 0.78 + 0.22 * sin(p.y * 0.0042 - t * 0.3 + 0.7);

  float body = 0.10 + 0.17 * cyl * cyl + 0.06 * band;
  float3 rgb = tint * (body * lift + spec * 0.42);
  rgb += cD * (spec * spec * 0.16 + groove * groove * 0.10) * lift;
  rgb += cD * seamLine * 0.16 + mix(cC, cD, 0.5) * seamGlow * 0.20;
  rgb += tint * seamGlow * 0.08;
  rgb += cA * gauss(spec, 0.35) * 0.08 * 0.0;

  rgb *= edgeMask(x, y, 0.26, 0.14);
  return rgb;
}
"""

    private const val LENS = """
float3 lensDisc(float2 q, float R, float t, float coreHalf, float aaW, float3 colA, float3 colB, float3 cD) {
  float r = max(length(q), 1e-4);
  float inside = smoothstep(R + aaW, R - aaW, r);
  float rim = r - R;
  float rimCore = lineCov(rim, coreHalf, aaW);
  float rimGlow = gauss(rim, 7.0) * 0.32;
  float rimHalo = gauss(rim, 22.0) * 0.06;
  float fringeR = lineCov(rim - 5.5, coreHalf * 0.8, aaW);
  float fringeB = lineCov(rim + 5.5, coreHalf * 0.8, aaW);

  float2 n = q / r;
  float hue = 0.5 + 0.5 * (n.x * 0.72 + n.y * 0.69);
  float3 col = mix(colA, colB, hue);

  float caustic = pow(max(cos(r * TAU / 31.0 - t * 1.4 + hue * 3.0), 0.0), 5.0);
  float edgeFocus = smoothstep(R * 0.35, R * 0.96, r);
  float fill = (0.030 + 0.055 * (1.0 - r / R)) * inside;
  float caust = caustic * edgeFocus * inside * 0.11;

  float dir = max(dot(n, normalize(float2(-0.58, -0.81))), 0.0);
  float crescent = gauss(rim + R * 0.085, R * 0.045) * pow(dir, 2.5) * inside;
  float crescent2 = gauss(rim + R * 0.17, R * 0.028) * pow(max(dot(n, normalize(float2(0.62, 0.78))), 0.0), 6.0) * inside;

  float3 rgb = col * (fill + caust);
  rgb += col * rimCore * 0.62 + cD * rimCore * rimCore * 0.24;
  rgb += col * rimGlow * 0.55 + col * rimHalo;
  rgb += colA * fringeR * 0.30 + colB * fringeB * 0.30;
  rgb += cD * (crescent * 0.55 + crescent2 * 0.35);
  return rgb;
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.55, 0.75 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = vivid(uColA.rgb, 1.45);
  float3 cB = vivid(uColB.rgb, 1.45);
  float3 cC = vivid(uColC.rgb, 1.45);
  float3 cD = uColD.rgb;

  float2 c1 = float2(w * 0.64 + 10.0 * sin(t + 0.4), h * 0.32 + 12.0 * cos(t * 0.8));
  float2 c2 = float2(w * 0.24 + 8.0 * cos(t + 1.7), h * 0.72 + 10.0 * sin(t + 2.3));
  float2 c3 = float2(w * 0.86 + 6.0 * sin(t + 3.0), h * 0.88 + 8.0 * cos(t + 1.1));

  float3 rgb = float3(0.0);
  rgb += lensDisc(p - c1, 0.44 * 411.0, t, coreHalf, aaW, cA, cB, cD);
  rgb += lensDisc(p - c2, 0.28 * 411.0, -t, coreHalf, aaW, cB, cC, cD) * 0.85;
  rgb += lensDisc(p - c3, 0.15 * 411.0, t, coreHalf * 0.9, aaW, cC, cA, cD) * 0.72;

  rgb *= edgeMask(x, y, 0.26, 0.14);
  return rgb;
}
"""

    private const val FROST = """
float frost(float2 d, float rot, float R, float stepLen, float seed, float t,
            float coreHalf, float aaW) {
  float r = length(d);
  float th = atan(d.y, d.x) + rot + 0.05 * sin(t * 0.6 + seed);
  float sector = TAU / 6.0;
  float a = mod(th + sector * 0.5, sector) - sector * 0.5;
  float sd = r * sin(a);
  float along = r * cos(a);
  float armD = abs(sd);
  float r0 = floor(along / stepLen) * stepLen;
  float ph = r0 / stepLen + seed;
  float grow = step(stepLen * 0.55, r0) * (0.55 + 0.45 * hash11(ph * 1.7 + 2.3));
  float twigA = abs((along - r0) * 0.8660254 - sd * 0.5);
  float twigB = abs((along - r0) * 0.8660254 + sd * 0.5);
  float tpA = (along - r0) * 0.5 + sd * 0.8660254;
  float tpB = (along - r0) * 0.5 - sd * 0.8660254;
  float tLen = stepLen * 0.78;
  float lenA = smoothstep(tLen, tLen * 0.72, tpA) * step(0.0, tpA);
  float lenB = smoothstep(tLen, tLen * 0.72, tpB) * step(0.0, tpB);
  float arm = lineCov(armD, coreHalf, aaW);
  float tA = lineCov(twigA, coreHalf * 0.82, aaW) * lenA;
  float tB = lineCov(twigB, coreHalf * 0.82, aaW) * lenB;
  float taper = 1.0 - smoothstep(R * 0.62, R, along);
  float nearR = r + 0.0;
  taper *= smoothstep(4.0, stepLen * 0.9, nearR) * 0.35 + 0.65;
  float minT = min(twigA, twigB);
  float glow = exp(-armD * armD / (2.0 * 5.0 * 5.0)) * 0.26
             + exp(-minT * minT / (2.0 * 3.5 * 3.5)) * 0.10 * grow;
  return (arm + max(tA, tB) * 0.80 * grow + glow * taper) * taper;
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.55, 0.75 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = vivid(uColA.rgb, 1.42);
  float3 cB = vivid(uColB.rgb, 1.42);
  float3 cC = vivid(uColC.rgb, 1.42);
  float3 cD = uColD.rgb;

  float2 o1 = float2(w * 0.84, h * 0.13);
  float2 o2 = float2(w * 0.12, h * 0.84);
  float2 o3 = float2(w * 0.10, h * 0.20);
  float R1 = 0.60 * 411.0;
  float R2 = 0.46 * 411.0;
  float R3 = 0.26 * 411.0;

  float f1 = frost(p - o1, 0.42, R1, 56.0, 1.3, t, coreHalf, aaW);
  float f2 = frost(p - o2, 1.08, R2, 48.0, 4.7, t, coreHalf, aaW);
  float f3 = frost(p - o3, 0.15, R3, 36.0, 9.1, t, coreHalf, aaW);

  float3 col1 = mix(cA, cB, 0.35 + 0.25 * sin(x * 4.0 + t * 0.3));
  float3 col2 = mix(cB, cC, 0.40 + 0.25 * sin(y * 4.0 - t * 0.3));
  float3 col3 = mix(cC, cA, 0.50);

  float3 rgb = col1 * f1 * 0.95 + col2 * f2 * 0.85 + col3 * f3 * 0.70;
  rgb += cD * (f1 * f1 * 0.26 + f2 * f2 * 0.20 + f3 * f3 * 0.14);

  float m1 = exp(-dot(p - o1, p - o1) / (2.0 * 0.42 * 0.42 * 411.0 * 411.0));
  float m2 = exp(-dot(p - o2, p - o2) / (2.0 * 0.36 * 0.36 * 411.0 * 411.0));
  rgb += mix(cA, cC, 0.5) * (m1 + m2 * 0.8) * 0.06;

  rgb *= edgeMask(x, y, 0.24, 0.13);
  return rgb;
}
"""

    private const val SCOPE = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.58, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 accent = uColA.rgb;
  float l = dot(accent, float3(0.299, 0.587, 0.114));
  float3 col = clamp(mix(float3(l), accent, 1.35), 0.0, 1.0);
  if (uParams.y > 0.5) {
    col = clamp(mix(float3(l), accent, 1.15), 0.0, 1.0);
  }
  float3 hot = uColD.rgb;

  float3 rgb = float3(0.0);

  // graticule: 10 x N squares with dotted minor lines
  float cellG = 41.1;
  float2 gq = p / cellG;
  float2 gf = abs(fract(gq + 0.5) - 0.5) * cellG;
  float gl = max(lineCov(gf.x, 0.45, aaW), lineCov(gf.y, 0.45, aaW));
  float gGlow = exp(-gf.x * gf.x / (2.0 * 2.2 * 2.2)) * 0.05 + exp(-gf.y * gf.y / (2.0 * 2.2 * 2.2)) * 0.05;
  float minor = 0.30 + 0.25 * (0.5 + 0.5 * sin(p.x * 0.035 + p.y * 0.031 - t * 0.6));
  rgb += col * (gl * 0.34 + gGlow) * minor;

  // central trigger axis, brighter with tick marks
  float axisY = abs(p.y - h * 0.50);
  float axisX = abs(p.x - w * 0.50);
  rgb += col * lineCov(axisY, 0.5, aaW) * 0.30;
  rgb += col * lineCov(axisX, 0.5, aaW) * 0.22;
  float tick = abs(fract(p.x / (cellG * 0.2) + 0.5) - 0.5) * (cellG * 0.2);
  float tickFade = 1.0 - smoothstep(2.5, 8.0, axisY);
  rgb += col * lineCov(tick, 0.5, aaW) * tickFade * 0.30;

  // channel 1: main trace
  float k1 = 0.026;
  float k2 = 0.063;
  float k3 = 0.141;
  float a1 = 0.56;
  float a2 = 0.28;
  float a3 = 0.12;
  float ph1 = 1.7;
  float ph2 = -2.4;
  float ph3 = 3.3;
  float env1 = smoothstep(0.0, 0.10, x) * smoothstep(1.0, 0.90, x);
  float wv1 = a1 * sin(p.x * k1 + t * 1.5 + 0.2)
            + a2 * sin(p.x * k2 - t * 2.2 + ph1)
            + a3 * sin(p.x * k3 + t * 3.1 + ph2);
  float dw1 = a1 * k1 * cos(p.x * k1 + t * 1.5 + 0.2)
            + a2 * k2 * cos(p.x * k2 - t * 2.2 + ph1)
            + a3 * k3 * cos(p.x * k3 + t * 3.1 + ph2);
  float yc1 = h * 0.50;
  float amp1 = 54.0;
  float y1 = yc1 + amp1 * wv1 * env1;
  float d1 = (p.y - y1) / sqrt(1.0 + dw1 * dw1 * amp1 * amp1);
  float core1 = lineCov(d1, coreHalf, aaW);
  float glow1 = exp(-d1 * d1 / (2.0 * 5.5 * 5.5)) * 0.36 + exp(-abs(d1) / 20.0) * 0.08;
  // phosphor fill under the trace
  float under1 = smoothstep(0.0, 42.0, p.y - y1) * (1.0 - smoothstep(0.0, 2.0, -(p.y - y1)));
  rgb += col * (core1 * 0.92 + glow1) * env1;
  rgb += hot * core1 * core1 * 0.50 * env1;
  rgb += col * under1 * 0.055 * env1;

  // channel 2: smaller, phase shifted
  float env2 = smoothstep(0.0, 0.12, x) * smoothstep(1.0, 0.88, x);
  float wv2 = 0.50 * sin(p.x * 0.047 - t * 1.9 + 0.8)
            + 0.32 * sin(p.x * 0.101 + t * 2.6 + 2.2);
  float dw2 = 0.50 * 0.047 * cos(p.x * 0.047 - t * 1.9 + 0.8)
            + 0.32 * 0.101 * cos(p.x * 0.101 + t * 2.6 + 2.2);
  float yc2 = h * 0.73;
  float amp2 = 26.0;
  float y2 = yc2 + amp2 * wv2 * env2;
  float d2 = (p.y - y2) / sqrt(1.0 + dw2 * dw2 * amp2 * amp2);
  float core2 = lineCov(d2, coreHalf * 0.85, aaW);
  float glow2 = exp(-d2 * d2 / (2.0 * 4.5 * 4.5)) * 0.26 + exp(-abs(d2) / 16.0) * 0.05;
  rgb += col * (core2 * 0.66 + glow2) * env2 * 0.85;
  rgb += hot * core2 * core2 * 0.28 * env2;

  // channel 3: top, faint reference
  float env3 = smoothstep(0.0, 0.14, x) * smoothstep(1.0, 0.86, x);
  float wv3 = 0.5 * sin(p.x * 0.083 + t * 2.7 + 4.0) + 0.3 * sin(p.x * 0.031 - t * 1.2 + 0.5);
  float y3 = h * 0.24 + 18.0 * wv3 * env3;
  float d3 = p.y - y3;
  float core3 = lineCov(d3, coreHalf * 0.8, aaW);
  float glow3 = exp(-d3 * d3 / (2.0 * 4.0 * 4.0)) * 0.22;
  rgb += col * (core3 * 0.52 + glow3) * env3 * 0.75;

  // leading-edge marker dot riding the main trace
  float markX = w * (0.12 + 0.76 * fract(phase * 1.0 + 0.05));
  float mx = fract(markX / w);
  float envM = smoothstep(0.0, 0.10, mx) * smoothstep(1.0, 0.90, mx);
  float wm = a1 * sin(markX * k1 + t * 1.5 + 0.2) + a2 * sin(markX * k2 - t * 2.2 + ph1) + a3 * sin(markX * k3 + t * 3.1 + ph2);
  float2 mp = float2(markX, yc1 + amp1 * wm * envM);
  float md = length(p - mp);
  rgb += hot * exp(-md * md / (2.0 * 6.0 * 6.0)) * 0.8;
  rgb += col * exp(-md / 12.0) * 0.35;

  rgb *= edgeMask(x, y, 0.30, 0.14);
  return rgb;
}
"""

    private const val SCAN = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float ph = uRes.w;
  float t = ph * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.55, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 accent = uColA.rgb;
  float l = dot(accent, float3(0.299, 0.587, 0.114));
  float3 col = clamp(mix(float3(l), accent, 1.35), 0.0, 1.0);
  if (uParams.y > 0.5) {
    col = clamp(mix(float3(l), accent, 1.15), 0.0, 1.0);
  }
  float3 hot = uColD.rgb;

  float3 rgb = float3(0.0);

  // scanning beam travels top to bottom once per phase cycle
  float beamY = (fract(ph + 0.18) * 1.16 - 0.08) * h;
  float trail = beamY - p.y;
  float beamCore = exp(-trail * trail / (2.0 * 2.4 * 2.4)) * 0.9;
  float beamWake = step(0.0, trail) * exp(-trail / 70.0) * 0.26 + step(0.0, trail) * exp(-trail / 210.0) * 0.10;
  float beamAhead = step(trail, 0.0) * exp(trail / 9.0) * 0.16;

  // CRT raster lines
  float raster = abs(fract(p.y / 4.2 + 0.5) - 0.5) * 4.2;
  float rl = lineCov(raster, 0.55, 0.75);
  float sweepMod = 0.45 + 0.55 * exp(-max(trail, 0.0) / 150.0);
  rgb += col * rl * 0.075 * sweepMod;
  rgb += col * (1.0 - rl) * 0.018 * sweepMod;

  // dot-matrix cells: phosphor dots lit when the beam passes, then decay
  float cellW = 13.0;
  float cellH = 17.0;
  float2 g = float2(p.x / cellW, p.y / cellH);
  float2 id = floor(g);
  float2 f = fract(g) - 0.5;
  float2 dpos = f * float2(cellW, cellH);
  float hh = hash21(id + 1.3);
  float hh2 = hash21(id * 1.7 + 5.9);
  float present = step(0.42, hh);
  float dotR = 1.9 + 1.1 * hh2;
  float dd = length(dpos);
  float dot = 1.0 - smoothstep(dotR - aaW * 0.5, dotR + aaW * 0.5, dd);
  float dotGlow = exp(-dd * dd / (2.0 * 5.5 * 5.5)) * 0.22;
  float cy = (id.y + 0.5) * cellH;
  float behind = beamY - cy;
  float lit = step(0.0, behind) * exp(-behind / 190.0);
  float nearBeam = exp(-behind * behind / (2.0 * 12.0 * 12.0)) + step(behind, 0.0) * exp(behind / 5.0) * 0.5;
  float flick = 0.70 + 0.30 * sin(t * 1.7 + hh * TAU + x * 5.0);
  float inten = (0.10 + 0.90 * lit) * flick * present;
  float3 dcol = mix(col, mix(col, hot, 0.45), hh2);
  rgb += dcol * (dot + dotGlow) * inten * 0.52;
  rgb += hot * dot * nearBeam * present * 0.85 * step(0.62, hh);

  // column dividers
  float colD = abs(fract(p.x / (cellW * 4.0) + 0.5) - 0.5) * (cellW * 4.0);
  rgb += col * lineCov(colD, 0.45, aaW) * 0.06 * sweepMod;

  // bright beam
  float beamSpan = smoothstep(0.0, 0.06, y) * smoothstep(1.0, 0.94, y);
  rgb += col * (beamCore + beamWake + beamAhead) * beamSpan * 0.70;
  rgb += hot * beamCore * beamSpan * 0.45;
  rgb += mix(col, hot, 0.5) * beamCore * beamCore * beamSpan * 0.35;

  // sweeping edge glitch bars: thin horizontal highlight lines
  float barY = fract(p.y / cellH + 0.5) * cellH;
  float bar1 = step(0.985, hash21(float2(floor(p.y / cellH), floor(ph * 3.0)))) * lineCov(barY, 1.4, aaW);
  rgb += mix(col, hot, 0.5) * bar1 * 0.38;

  rgb *= edgeMask(x, y, 0.28, 0.14);
  return rgb;
}
"""

    private const val BAUD = """
float bitLevel(float id, float ch) {
  return step(0.50, hash11(id * 1.7 + ch * 7.3 + 2.0));
}

float2 logicWave(float2 p, float base, float amp, float seg, float flow, float ch,
                 float coreHalf, float aaW) {
  float s = p.x / seg + flow;
  float id = floor(s);
  float fx = fract(s);
  float v0 = bitLevel(id, ch);
  float v1 = bitLevel(id + 1.0, ch);
  float y0 = base + (v0 - 0.5) * amp;
  float y1 = base + (v1 - 0.5) * amp;
  float dH = abs(p.y - y0);
  float ex = (1.0 - fx) * seg;
  float ey = p.y - clamp(p.y, min(y0, y1), max(y0, y1));
  float dE = length(float2(ex, ey));
  float edge = step(0.5, abs(v1 - v0));
  float d = min(dH, mix(1e4, dE, edge));
  float core = lineCov(d, coreHalf, aaW);
  float glow = exp(-d * d / (2.0 * 5.0 * 5.0)) * 0.30 + exp(-d / 17.0) * 0.06;
  float pulse = 0.5 + 0.5 * sin(s * 1.1 - flow * 2.0 + ch * 2.1);
  pulse = pulse * pulse;
  pulse = pulse * pulse;
  float high = v0;
  return float2(core * (0.50 + 0.42 * high + 0.35 * pulse) + glow * (0.55 + 0.45 * high + 0.4 * pulse),
                core * high);
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float phase = uRes.w;
  float t = phase * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.58, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 accent = uColA.rgb;
  float l = dot(accent, float3(0.299, 0.587, 0.114));
  float3 col = clamp(mix(float3(l), accent, 1.35), 0.0, 1.0);
  if (uParams.y > 0.5) {
    col = clamp(mix(float3(l), accent, 1.15), 0.0, 1.0);
  }
  float3 hot = uColD.rgb;

  float3 rgb = float3(0.0);

  // channel timing strip in the middle: clock ticks
  for (int i = 0; i < 5; i++) {
    float fi = float(i);
    float base = h * (0.13 + 0.185 * fi);
    float amp = 26.0 + 4.0 * mod(fi, 2.0);
    float seg = 22.0 + mod(fi * 13.0, 17.0);
    float dir = mod(fi, 2.0) < 0.5 ? 1.0 : -1.0;
    float flow = phase * (2.0 + 0.55 * fi) * dir + fi * 3.7;
    float2 wv = logicWave(p, base, amp, seg, flow, fi + 1.0, coreHalf, aaW);
    float3 c = mix(col, hot, 0.15 + 0.22 * mod(fi, 3.0));
    rgb += c * wv.x * 0.92;
    rgb += hot * wv.y * 0.22;

    // faint threshold rail behind each channel
    float railD = abs(p.y - (base - amp * 0.5));
    rgb += col * exp(-railD * railD / (2.0 * 1.1 * 1.1)) * 0.035;
  }

  // bit-time grid ticks along the top and bottom margins
  float tickP = 11.0;
  float ty = abs(fract(p.y / tickP + 0.5) - 0.5) * tickP;
  float edgeBand = smoothstep(0.075, 0.03, y) + smoothstep(0.925, 0.97, y);
  rgb += col * lineCov(ty, 0.5, aaW) * edgeBand * 0.30;
  float tx = abs(fract(p.x / 88.0 + 0.5) - 0.5) * 88.0;
  rgb += col * lineCov(tx, 0.5, aaW) * edgeBand * 0.42;

  rgb *= edgeMask(x, y, 0.26, 0.13);
  return rgb;
}
"""

    private const val PROMPT = """
float sdSeg(float2 p, float2 a, float2 b) {
  float2 pa = p - a;
  float2 ba = b - a;
  float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0);
  return length(pa - ba * h);
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float ph = uRes.w;
  float t = ph * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.55, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 accent = uColA.rgb;
  float l = dot(accent, float3(0.299, 0.587, 0.114));
  float3 col = clamp(mix(float3(l), accent, 1.35), 0.0, 1.0);
  if (uParams.y > 0.5) {
    col = clamp(mix(float3(l), accent, 1.15), 0.0, 1.0);
  }
  float3 hot = uColD.rgb;

  float3 rgb = float3(0.0);

  float rowH = 34.0;
  float rowF = p.y / rowH;
  float row = floor(rowF);
  float fy = (fract(rowF) - 0.5) * rowH;

  float rh = hash11(row * 1.91 + 0.7);
  float rh2 = hash11(row * 3.37 + 4.1);
  // some rows are commands (chevron + tokens), others are indented output
  float isCmd = step(0.36, rh);
  float indent = (1.0 - isCmd) * (16.0 + 22.0 * floor(rh2 * 2.0 + 0.2));
  float x0 = w * 0.07 + indent;

  // chevron '>'
  float2 cp = float2(p.x - x0, fy);
  float chev = min(sdSeg(cp, float2(-4.6, -4.8), float2(0.2, 0.0)),
                   sdSeg(cp, float2(0.2, 0.0), float2(-4.6, 4.8)));
  float chevCore = lineCov(chev, coreHalf, aaW);
  float chevGlow = exp(-chev * chev / (2.0 * 4.5 * 4.5)) * 0.28;

  // token blocks after the chevron, snapped to a loose character grid
  float pitch = 13.0;
  float gap = 5.0;
  float tx = p.x - (x0 + 15.0);
  float cell = floor(tx / pitch);
  float fx = fract(tx / pitch) - 0.5;
  float bh = (cell >= 0.0) ? hash21(float2(row * 7.3 + 1.3, cell * 1.7 + 2.9)) : 1.0;
  float bh2 = (cell >= 0.0) ? hash21(float2(row * 2.1 + 5.3, cell * 3.1 + 7.7)) : 1.0;
  // decide which cells are occupied: a command row has a first token, then gaps
  float maxCells = 3.0 + floor(rh2 * 7.0);
  float tokens = step(0.16, bh) * step(cell, maxCells);
  // make long words: join up to 3 cells
  float wordId = floor(cell / 3.0);
  float wordOn = (wordId == 0.0) ? 1.0 : step(0.42, hash21(float2(row * 5.1 + 3.3, wordId + 1.9)));
  tokens *= wordOn;
  float wordLen = 1.0 + floor(hash21(float2(row * 4.7 + 6.1, wordId + 0.7)) * 3.0);
  tokens *= step(mod(cell, 3.0) + 0.5, wordLen);
  tokens *= step(cell, maxCells);
  float halfW = (pitch - gap) * 0.5;
  float dd = max(abs(fx) * pitch - halfW, 0.0);
  float dy = max(abs(fy) - 2.4, 0.0);
  float sdBlock = length(float2(dd, dy)) - 1.4;
  float blockCore = 1.0 - smoothstep(-aaW * 0.4, aaW * 0.6, sdBlock);
  float blockGlow = exp(-max(sdBlock, 0.0) * max(sdBlock, 0.0) / (2.0 * 3.6 * 3.6)) * 0.26;

  // highlight one command row at a time with a cursor block
  float curRow = floor(fract(ph * 2.0 + 0.12) * 7.0) * 3.0 + 1.0;
  float isCur = (row == curRow) ? 1.0 : 0.0;
  float blink = step(0.42, fract(ph * 8.0));
  float curCell = maxCells + 1.0 + floor(rh2 * 2.0);
  float cursor = isCur * blink * step(abs(cell - curCell), 0.5) * step(0.0, tx);
  float cursorCore = 1.0 - smoothstep(-aaW * 0.4, aaW * 0.6, sdBlock);

  float rowDim = 0.42 + 0.58 * smoothstep(0.12, 0.92, rh);
  float rowPulse = 0.72 + 0.28 * sin(t * 0.9 + row * 0.7);
  float visible = isCmd;
  float fade = smoothstep(0.0, 0.08, x) * smoothstep(1.0, 0.90, x);

  rgb += col * (chevCore * 0.92 + chevGlow) * visible * rowDim * rowPulse * fade;
  rgb += hot * chevCore * chevCore * 0.30 * visible * rowDim * fade;

  float3 tcol = mix(col, hot, 0.16 + 0.28 * bh2);
  float blockOn = tokens;
  rgb += tcol * (blockCore * 0.62 + blockGlow) * blockOn * visible * rowDim * rowPulse * fade;
  rgb += hot * blockCore * 0.16 * blockOn * visible * rowDim * fade;
  rgb += hot * (cursorCore * 0.95 + exp(-max(sdBlock, 0.0) / 4.0) * 0.30) * cursor * visible * fade;

  rgb *= edgeMask(x, y, 0.28, 0.14);
  return rgb;
}
"""

    private const val VORTEX = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float ph = uRes.w;
  float t = ph * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.60, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = vivid(uColA.rgb, 1.42);
  float3 cB = vivid(uColB.rgb, 1.42);
  float3 cC = vivid(uColC.rgb, 1.42);
  float3 cD = uColD.rgb;

  float2 center = float2(w * 0.64, h * 0.33);
  float2 q = (p - center) / 411.0;
  float r = max(length(q), 1e-4);
  float th = atan(q.y, q.x);

  float3 rgb = float3(0.0);

  // layer 1: three main arms, winding outward
  {
    float arms = 3.0;
    float twist = 1.15;
    float s = (th / TAU) * arms + r * twist - ph * 1.2;
    float f = fract(s + 0.5) - 0.5;
    float dsdr = twist / 411.0;
    float dsdth = (arms / TAU) / (r * 411.0);
    float grad = sqrt(dsdr * dsdr + dsdth * dsdth);
    float dpx = abs(f) / max(grad, 1e-5);
    float core = lineCov(dpx, coreHalf, aaW);
    float glow = exp(-dpx * dpx / (2.0 * 8.0 * 8.0)) * 0.42 + exp(-abs(dpx) / 22.0) * 0.10;
    float armId = floor(s + 0.5);
    float ah = hash11(armId * 1.7 + 3.3);
    float hue = 0.5 + 0.5 * sin(r * 5.0 - t * 0.9 + ah * 2.4);
    float3 col = mix(mix(cA, cB, hue), cC, ah * 0.75);
    float pulse = 0.5 + 0.5 * sin(r * 11.0 - t * 2.2 + ah * 5.0);
    pulse = pulse * pulse;
    float env = smoothstep(0.045, 0.20, r) * smoothstep(1.22, 0.42, r);
    rgb += col * (core * (0.72 + 0.42 * pulse) + glow * (0.62 + 0.5 * pulse)) * env;
    rgb += cD * core * core * env * (0.30 + 0.36 * pulse);
  }

  // layer 2: counter-winding fine filaments
  {
    float arms = 5.0;
    float twist = -0.55;
    float s = (th / TAU) * arms + r * twist + ph * 1.7;
    float f = fract(s + 0.5) - 0.5;
    float dsdr = abs(twist) / 411.0;
    float dsdth = (arms / TAU) / (r * 411.0);
    float grad = sqrt(dsdr * dsdr + dsdth * dsdth);
    float dpx = abs(f) / max(grad, 1e-5);
    float core = lineCov(dpx, coreHalf * 0.72, aaW);
    float glow = exp(-dpx * dpx / (2.0 * 5.0 * 5.0)) * 0.28;
    float ah = hash11(floor(s + 0.5) * 2.3 + 8.1);
    float3 col = mix(cB, cC, 0.5 + 0.5 * sin(r * 7.0 + t * 0.7 + ah * 4.0));
    float env = smoothstep(0.10, 0.32, r) * smoothstep(1.20, 0.45, r);
    rgb += col * (core * 0.60 + glow) * env * 0.62;
  }

  // glowing eye at the centre
  rgb += mix(cA, cB, 0.5 + 0.5 * sin(t + 0.4)) * exp(-r * r / (2.0 * 0.046 * 0.046)) * 0.65;
  rgb += cD * exp(-r * r / (2.0 * 0.014 * 0.014)) * 0.85;
  rgb += mix(cB, cC, 0.5) * exp(-r * r / (2.0 * 0.16 * 0.16)) * 0.10;

  rgb *= edgeMask(x, y, 0.24, 0.12);
  return rgb;
}
"""

    private const val HEX = """
float4 hexCoords(float2 uv) {
  float2 s = float2(1.0, 1.7320508);
  float4 hC = floor(float4(uv, uv - float2(0.5, 1.0)) / s.xyxy) + 0.5;
  float4 h = float4(uv - hC.xy * s, uv - (hC.zw + 0.5) * s);
  return dot(h.xy, h.xy) < dot(h.zw, h.zw) ? float4(h.xy, hC.xy) : float4(h.zw, hC.zw + 0.5);
}

float hexDist(float2 p) {
  float2 a = abs(p);
  return max(dot(a, float2(0.5, 0.8660254)), a.x);
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float ph = uRes.w;
  float t = ph * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.58, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = vivid(uColA.rgb, 1.42);
  float3 cB = vivid(uColB.rgb, 1.42);
  float3 cC = vivid(uColC.rgb, 1.42);
  float3 cD = uColD.rgb;

  float cellPx = 33.0;
  float4 hx = hexCoords(p / cellPx);
  float hd = hexDist(hx.xy);
  float edgePx = (0.5 - hd) * cellPx; // positive inside the hexagon
  float2 cq = (p / cellPx - hx.xy) * cellPx; // from cell centre, in px
  float2 cpos = p - cq;
  float cr = length(cpos - float2(w * 0.58, h * 0.34)) / 411.0;

  float ch = hash21(hx.zw + 2.7);
  float ch2 = hash21(hx.zw * 1.9 + 6.1);
  float wave = 0.5 + 0.5 * sin(ch * 6.0 + cr * 6.5 - t * 1.6);
  float pulse = 0.5 + 0.5 * sin(ch2 * 8.0 - cr * 4.0 + t * 1.1 + 1.7);
  float energy = 0.35 + 0.40 * wave + 0.25 * pulse;

  float core = lineCov(edgePx, coreHalf * 0.88, aaW);
  float glow = exp(-edgePx * edgePx / (2.0 * 5.0 * 5.0)) * 0.16 + exp(-abs(edgePx) / 13.0) * 0.035;

  // vertex sparks where three cells meet
  float vdist = abs(hd - 0.5) * cellPx;
  float3 col = mix(mix(cA, cB, ch), cC, ch2 * 0.75);

  float selected = step(0.80, ch);
  float fillMask = 1.0 - smoothstep(0.0, 1.2, edgePx);
  float3 fillCol = mix(col, cC, 0.35);
  float3 rgb = float3(0.0);
  rgb += fillCol * fillMask * (0.016 + 0.055 * selected) * (0.55 + 0.45 * pulse);
  rgb += col * (core + glow) * energy * (0.46 + 0.30 * selected);
  rgb += cD * core * core * (0.12 + 0.26 * wave * selected + 0.10 * pulse);
  rgb += mix(col, cD, 0.5) * glow * selected * 0.24;

  // a slow travelling bright cell sweep: diagonal light band
  float band = gauss(x * 0.72 + y * 0.28 - fract(ph + 0.3), 0.11);
  rgb += mix(cB, cC, 0.5) * band * (core * 0.55 + glow * 0.55) * 0.9;
  rgb += cD * band * core * core * 0.22;

  rgb *= edgeMask(x, y, 0.24, 0.12);
  return rgb;
}
"""

    private const val BEAM = """
float4 beamDist(float2 p, float ang, float off) {
  float2 n = float2(-sin(ang), cos(ang));
  float2 d = float2(cos(ang), sin(ang));
  return float4(dot(p, n) - off, dot(p, d), n.x, n.y);
}

float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float ph = uRes.w;
  float t = ph * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float coreHalf = max(0.58, 0.8 * uPerPx);
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = vivid(uColA.rgb, 1.45);
  float3 cB = vivid(uColB.rgb, 1.45);
  float3 cC = vivid(uColC.rgb, 1.45);
  float3 cD = uColD.rgb;

  float2 origin = float2(w * 0.5, h * 0.5);
  float2 q = p - origin;

  float a1 = -0.58 + 0.06 * sin(t * 0.4);
  float a2 = 0.46 + 0.05 * sin(t * 0.5 + 1.3);
  float a3 = 1.28 + 0.05 * sin(t * 0.35 + 2.4);
  float a4 = -1.18 + 0.04 * sin(t * 0.45 + 3.7);

  float o1 = 36.0 * sin(t * 0.55 + 0.3);
  float o2 = -28.0 * sin(t * 0.48 + 1.9);
  float o3 = 22.0 * sin(t * 0.40 + 3.1);
  float o4 = -18.0 * sin(t * 0.52 + 4.6);

  float4 b1 = beamDist(q, a1, o1);
  float4 b2 = beamDist(q, a2, o2);
  float4 b3 = beamDist(q, a3, o3);
  float4 b4 = beamDist(q, a4, o4);

  float d1 = b1.x; float d2 = b2.x; float d3 = b3.x; float d4 = b4.x;

  // beams fade a little toward their ends, but stay long
  float span1 = smoothstep(1.0, 0.72, abs(b1.y) / (sPx * 0.9));
  float span2 = smoothstep(1.0, 0.72, abs(b2.y) / (sPx * 0.9));
  float span3 = smoothstep(1.0, 0.70, abs(b3.y) / (sPx * 0.9));
  float span4 = smoothstep(1.0, 0.70, abs(b4.y) / (sPx * 0.9));

  float core1 = lineCov(d1, coreHalf * 1.25, aaW);
  float core2 = lineCov(d2, coreHalf * 1.05, aaW);
  float core3 = lineCov(d3, coreHalf * 0.90, aaW);
  float core4 = lineCov(d4, coreHalf * 0.80, aaW);

  float glow1 = exp(-d1 * d1 / (2.0 * 9.0 * 9.0)) * 0.42 + exp(-abs(d1) / 30.0) * 0.10;
  float glow2 = exp(-d2 * d2 / (2.0 * 7.0 * 7.0)) * 0.34 + exp(-abs(d2) / 24.0) * 0.08;
  float glow3 = exp(-d3 * d3 / (2.0 * 5.5 * 5.5)) * 0.28 + exp(-abs(d3) / 18.0) * 0.06;
  float glow4 = exp(-d4 * d4 / (2.0 * 4.5 * 4.5)) * 0.24 + exp(-abs(d4) / 15.0) * 0.05;

  float3 rgb = float3(0.0);
  rgb += cA * (core1 * 0.92 + glow1) * span1;
  rgb += cB * (core2 * 0.86 + glow2) * span2;
  rgb += cC * (core3 * 0.74 + glow3) * span3;
  rgb += mix(cA, cB, 0.5) * (core4 * 0.66 + glow4) * span4;

  rgb += cD * (core1 * core1 * 0.50 * span1 + core2 * core2 * 0.40 * span2
             + core3 * core3 * 0.30 * span3 + core4 * core4 * 0.24 * span4);

  // crossing nodes: bright flares where the beams intersect
  float n12 = exp(-(d1 * d1 + d2 * d2) / (2.0 * 7.0 * 7.0));
  float n13 = exp(-(d1 * d1 + d3 * d3) / (2.0 * 6.0 * 6.0));
  float n23 = exp(-(d2 * d2 + d3 * d3) / (2.0 * 5.0 * 5.0));
  float n14 = exp(-(d1 * d1 + d4 * d4) / (2.0 * 5.5 * 5.5));
  float n24 = exp(-(d2 * d2 + d4 * d4) / (2.0 * 5.0 * 5.0));
  float flarePulse = 0.72 + 0.28 * sin(t * 2.0);
  float nodes = n12 * 0.65 + n13 * 0.5 + n23 * 0.45 + n14 * 0.5 + n24 * 0.4;
  rgb += cD * exp(-(d1 * d1 + d2 * d2) / (2.0 * 2.4 * 2.4)) * 0.7 * flarePulse;
  rgb += mix(cA, cC, 0.5) * nodes * 0.55 * flarePulse;
  rgb += cD * nodes * nodes * 0.35 * flarePulse;

  // soft ambient rays from the crossing area
  rgb += mix(cA, cB, 0.5 + 0.5 * sin(t * 0.3)) * exp(-dot(q, q) / (2.0 * 0.30 * 0.30 * 411.0 * 411.0)) * 0.10;

  rgb *= edgeMask(x, y, 0.22, 0.11);
  return rgb;
}
"""

    private const val PULSE = """
float3 backdrop(float2 fragCoord) {
  float2 res = uRes.xy;
  float ph = uRes.w;
  float t = ph * TAU;
  float sPx = min(res.x, res.y);
  float uPerPx = 411.0 / sPx;
  float2 p = fragCoord * uPerPx;
  float w = res.x * uPerPx;
  float h = res.y * uPerPx;
  float x = p.x / w;
  float y = p.y / h;
  float aaW = max(0.85, 0.85 * uPerPx);

  float3 cA = vivid(uColA.rgb, 1.42);
  float3 cB = vivid(uColB.rgb, 1.42);
  float3 cC = vivid(uColC.rgb, 1.42);
  float3 cD = uColD.rgb;

  float3 rgb = float3(0.0);

  // mirrored equaliser-style bars around a horizontal pulse axis
  float axisY = h * 0.64;
  float pitch = 12.5;
  float halfW = 3.4;
  float cell = floor(p.x / pitch);
  float cx = (cell + 0.5) * pitch;
  float xn = cx / w;

  float envX = gauss(xn - 0.52, 0.34) * 0.82 + 0.16;
  float h1 = hash11(cell * 1.7 + 0.9);
  float h2 = hash11(cell * 3.1 + 5.3);
  float slow = 0.5 + 0.5 * sin(xn * 8.5 + t * 1.25 + h1 * 1.2);
  float fast = 0.5 + 0.5 * sin(xn * 19.0 - t * 2.3 + h2 * 4.0);
  float beat = 0.5 + 0.5 * sin(t * 2.0 + floor(xn * 6.0) * 0.6);
  float energy = 0.26 + 0.50 * slow * (0.40 + 0.60 * fast) + 0.24 * beat * envX;
  float barH = (10.0 + 74.0 * envX) * energy;

  float2 q = abs(p - float2(cx, axisY)) - float2(0.0, barH);
  float sd = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - halfW;

  float fill = 1.0 - smoothstep(-aaW * 0.3, aaW * 0.7, sd);
  float halo = exp(-max(sd, 0.0) * max(sd, 0.0) / (2.0 * 5.0 * 5.0)) * 0.30
             + exp(-max(sd, 0.0) / 14.0) * 0.05;

  float hgt = clamp(abs(p.y - axisY) / max(barH, 1.0), 0.0, 1.0);
  float3 col = mix(mix(cA, cB, xn), cC, hgt * 0.75);
  float barFade = smoothstep(0.0, 0.04, xn) * smoothstep(1.0, 0.96, xn);

  rgb += col * (fill * 0.72 + halo) * barFade;
  rgb += cD * fill * (0.16 + 0.30 * hgt * hgt) * barFade;
  rgb += mix(col, cD, 0.5) * fill * fill * hgt * 0.12 * barFade;

  // peak caps: short bright dashes above each bar's shoulder
  float capH = barH + 9.0;
  float2 cq = abs(p - float2(cx, axisY)) - float2(0.0, capH);
  float capSd = length(max(cq, 0.0)) + min(max(cq.x, cq.y), 0.0) - (halfW * 0.85);
  float capFill = 1.0 - smoothstep(-aaW * 0.3, aaW * 0.7, capSd);
  rgb += mix(cB, cD, 0.5) * capFill * 0.45 * barFade * step(0.32, h2);

  // axis line with a soft pulsing glow
  float axisD = abs(p.y - axisY);
  float axisPulse = 0.6 + 0.4 * sin(t * 1.6);
  rgb += col * lineCov(axisD, 0.55, aaW) * 0.34 * axisPulse;
  rgb += mix(cA, cC, 0.5) * exp(-axisD * axisD / (2.0 * 14.0 * 14.0)) * 0.07 * (0.5 + 0.5 * axisPulse);

  // reflection below the axis, fading quickly
  float refl = smoothstep(0.0, 1.0, (p.y - axisY) / (h * 0.28));
  rgb *= mix(1.0, 0.50, clamp((p.y - axisY) / 120.0, 0.0, 1.0) * 0.8);

  rgb *= edgeMask(x, y, 0.26, 0.13);
  return rgb;
}
"""
}
