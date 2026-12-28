package ai.opencode.core.ui

/**
 * AGSL sources for the dark backdrops, one per [AppearanceStyle] with a backdrop. Each is drawn
 * additively over the bloom layers in the draw area's local pixels. Geometry is normalised to a
 * 411-unit short side so previews and tablets keep the same composition, while line widths are
 * floored to whole pixels.
 *
 * Uniforms: uRes = width px, height px, px per dp, phase (0..1); uColA, uColB, uColC = primary,
 * secondary and tertiary inks; uColD = hot core; uParams = strength (0..1).
 */
internal object OpenCodeBackdropShaders {
    fun source(style: AppearanceStyle): String = when (style) {
        AppearanceStyle.Aurora -> AURORA
        AppearanceStyle.Glass -> GLASS
        AppearanceStyle.Terminal -> TERMINAL
        AppearanceStyle.Neon -> NEON
        AppearanceStyle.Classic -> throw IllegalArgumentException("Classic has no backdrop shader")
    }

    private const val AURORA = """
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

float3 vivid(float3 c, float s) {
  float l = dot(c, float3(0.299, 0.587, 0.114));
  return clamp(mix(float3(l), c, s), 0.0, 1.0);
}

float3 ribbon(float x, float y, float h, float hOverW, float base,
              float a1, float k1, float a2, float k2, float ph, float t, float dir,
              float glowW, float bandW, float strandSp, float coreHalf, float aaW,
              float3 cA, float3 cB, float3 cC, float3 cD, float strength, float tilt) {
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
  float lum = (core * 0.80 + glow + strands * band * env * 0.75) * strength;
  return col * lum + cD * (core * core) * 0.55 * strength;
}

half4 main(float2 fragCoord) {
  float2 res = uRes.xy;
  float px = uRes.z;
  float phase = uRes.w;
  float strength = uParams.x;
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
                coreHalf, aaW, cA, cB, cC, cD, strength, 1.6);
  rgb += ribbon(x, y, h, hOverW, 0.74, 0.095, 4.1, 0.034, 9.1, 2.1, t, -1.0, 26.0, 19.0, 2.6,
                coreHalf, aaW, cB, cA, cC, cD, strength, -1.5);
  rgb += ribbon(x, y, h, hOverW, 0.47, 0.120, 3.3, 0.040, 7.7, 4.0, t, 1.0, 30.0, 22.0, 3.0,
                coreHalf, aaW, cC, cA, cB, cD, strength, 1.7) * 0.78;

  // sparse star dust in the upper sky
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
    rgb += mix(cD, cB, hsh2) * star * tw * present * topMask * 0.7 * strength;
  }

  float ux = x - 0.5;
  float uy = y - 0.5;
  float edge = max(smoothstep(0.16, 0.5, abs(ux)) * 0.55, smoothstep(0.14, 0.52, abs(uy)));
  float mask = mix(0.30, 1.0, clamp(edge, 0.0, 1.0));
  rgb *= mask;

  return half4(half3(clamp(rgb, 0.0, 1.0)), 1.0);
}
"""

    private const val GLASS = """
uniform float4 uRes;
uniform float4 uColA;
uniform float4 uColB;
uniform float4 uColC;
uniform float4 uColD;
uniform float4 uParams;

const float TAU = 6.28318530718;

float3 vivid(float3 c, float s) {
  float l = dot(c, float3(0.299, 0.587, 0.114));
  return clamp(mix(float3(l), c, s), 0.0, 1.0);
}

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

half4 main(float2 fragCoord) {
  float2 res = uRes.xy;
  float px = uRes.z;
  float phase = uRes.w;
  float strength = uParams.x;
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
  float sheen = exp(-pow((diag - pos) / 0.16, 2.0));
  rgb += cD * sheen * 0.022;
  float glint = exp(-pow((diag - pos - 0.055) / 0.028, 2.0));
  rgb += mix(cD, cB, 0.5) * glint * 0.030;

  rgb *= strength;

  float ux = x - 0.5;
  float uy = y - 0.5;
  float edge = max(smoothstep(0.16, 0.5, abs(ux)) * 0.55, smoothstep(0.14, 0.52, abs(uy)));
  float mask = mix(0.30, 1.0, clamp(edge, 0.0, 1.0));
  rgb *= mask;

  return half4(half3(clamp(rgb, 0.0, 1.0)), 1.0);
}
"""

    private const val TERMINAL = """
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
  return (core * energy + glow * (0.35 + 0.85 * env));
}

half4 main(float2 fragCoord) {
  float2 res = uRes.xy;
  float px = uRes.z;
  float phase = uRes.w;
  float strength = uParams.x;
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
  rgb += col * (hline + vline) * 0.028 * strength;

  float scan = 0.5 + 0.5 * cos(p.y * TAU / 3.2);
  scan = scan * scan;
  scan = scan * scan;
  scan = scan * scan;
  rgb *= 0.80 + 0.20 * scan;
  rgb += col * scan * 0.022 * strength;

  float ux = x - 0.5;
  float uy = y - 0.5;
  float edge = max(smoothstep(0.16, 0.5, abs(ux)) * 0.55, smoothstep(0.14, 0.52, abs(uy)));
  float mask = mix(0.34, 1.0, clamp(edge, 0.0, 1.0));
  rgb *= mask;

  return half4(half3(clamp(rgb, 0.0, 1.0)), 1.0);
}
"""

    private const val NEON = """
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

float3 vivid(float3 c, float s) {
  float l = dot(c, float3(0.299, 0.587, 0.114));
  return clamp(mix(float3(l), c, s), 0.0, 1.0);
}

float hash1(float n) {
  return fract(sin(n * 127.1 + 3.7) * 43758.5453);
}

half4 main(float2 fragCoord) {
  float2 res = uRes.xy;
  float px = uRes.z;
  float phase = uRes.w;
  float strength = uParams.x;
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

  // family A: steep fibers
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
    float h1 = hash1(id * 1.7 + 0.3);
    float h2 = hash1(id * 3.1 + 5.0);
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
    float lum = (core + glow * 0.75) * energy * present * 1.05 * strength;
    rgb += col * lum + cD * core * (0.18 + 0.55 * pulse) * present * strength;
  }

  // family B: shallow fibers crossing back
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
    float h1 = hash1(id * 2.3 + 11.0);
    float h2 = hash1(id * 4.7 + 23.0);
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
    float lum = (core + glow * 0.7) * energy * present * 0.95 * strength;
    rgb += col * lum + cD * core * (0.14 + 0.50 * pulse) * present * strength;
  }

  // soft diagonal light shafts
  {
    float2 dir = float2(0.927, 0.375);
    float2 nrm = float2(-0.375, 0.927);
    float v = dot(p, nrm) / 411.0;
    float u = dot(p, dir) / 411.0;
    float shaft1 = exp(-pow((v - 0.18 - 0.06 * sin(t + 0.6)) / 0.12, 2.0));
    float shaft2 = exp(-pow((v + 0.62 + 0.05 * sin(t + 2.1)) / 0.09, 2.0));
    float fade = 0.55 + 0.45 * sin(u * 1.3 - t + 1.0);
    rgb += (cA * shaft1 * 0.055 + cB * shaft2 * 0.050) * fade * strength;
  }

  float ux = x - 0.5;
  float uy = y - 0.5;
  float edge = max(smoothstep(0.16, 0.5, abs(ux)) * 0.55, smoothstep(0.14, 0.52, abs(uy)));
  float mask = mix(0.28, 1.0, clamp(edge, 0.0, 1.0));
  rgb *= mask;

  return half4(half3(clamp(rgb, 0.0, 1.0)), 1.0);
}
"""
}
