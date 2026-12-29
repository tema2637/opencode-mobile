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
        AppearanceBackdrop.Caustics -> CAUSTICS
        AppearanceBackdrop.Prism -> PRISM
        AppearanceBackdrop.Bokeh -> BOKEH
        AppearanceBackdrop.Facets -> FACETS
        AppearanceBackdrop.Trace -> TRACE
        AppearanceBackdrop.Rain -> RAIN
        AppearanceBackdrop.Circuit -> CIRCUIT
        AppearanceBackdrop.Radar -> RADAR
        AppearanceBackdrop.Fibers -> FIBERS
        AppearanceBackdrop.Grid -> GRID
        AppearanceBackdrop.Tunnel -> TUNNEL
        AppearanceBackdrop.Bolt -> BOLT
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
}
