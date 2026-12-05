#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec4 tintColor;
layout(location = 1) in vec2 uv;
layout(location = 2) flat in vec4 cosmosParams; // x = time, y = aspect, z = splitFrac, w = progress
layout(location = 3) flat in vec3 haloMeta;     // x = haloCenterY, y = intensity, z = creditsBlend
layout(location = 4) flat in vec3 accentRgb;

layout(location = 0) out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 34.53);
    return fract(p.x * p.y);
}

vec2 hash22(vec2 p) {
    float n = hash21(p);
    return vec2(n, hash21(p + vec2(41.7, 19.3)));
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbm(vec2 p) {
    float sum = 0.0;
    float amp = 0.52;
    mat2 rot = mat2(0.80, -0.60, 0.60, 0.80);
    for (int i = 0; i < 4; i++) {
        sum += amp * valueNoise(p);
        p = rot * p * 2.04 + vec2(13.1, 7.7);
        amp *= 0.5;
    }
    return sum;
}

vec3 starLayer(vec2 coord, float density, float speed, float time, float seedOffset) {
    vec2 p = coord * density;
    p.y += time * speed;
    vec2 id = floor(p);
    vec2 gv = fract(p) - 0.5;

    float rnd = hash21(id + seedOffset);
    if (rnd < 0.78) {
        return vec3(0.0);
    }
    vec2 jitter = (hash22(id + seedOffset * 1.7) - 0.5) * 0.68;
    float dist = length(gv - jitter);

    // Crisp sub-pixel pinpoint star with delicate astronomical halo (never blocky squares).
    float size = mix(0.022, 0.052, pow(hash21(id + 91.3 + seedOffset), 3.0));
    float core = smoothstep(size, 0.0, dist);
    float halo = exp(-dist * 18.0) * 0.28;
    float phase = hash21(id + 23.7 + seedOffset) * 6.2831;
    float twinkle = 0.62 + 0.38 * sin(time * (0.9 + rnd * 1.4) + phase);
    float brightness = (core + halo) * twinkle * mix(0.32, 0.95, (rnd - 0.78) / 0.22);

    float temp = hash21(id + 53.1 + seedOffset);
    vec3 starCol = mix(
        vec3(0.76, 0.91, 0.98),
        mix(vec3(0.96, 0.94, 0.88), vec3(0.86, 0.80, 0.98), smoothstep(0.65, 1.0, temp)),
        smoothstep(0.15, 0.75, temp)
    );
    return starCol * brightness;
}

void main() {
    float time = cosmosParams.x;
    float aspect = max(0.5, cosmosParams.y);
    float splitX = clamp(cosmosParams.z, 0.0, 0.65);
    float progress = clamp(cosmosParams.w, 0.0, 1.0);
    float haloY = clamp(haloMeta.x, 0.15, 0.85);
    float intensity = clamp(haloMeta.y, 0.0, 1.0);
    float dawnRaw = clamp(haloMeta.z, 0.0, 1.0);
    float dawn = dawnRaw * dawnRaw * (3.0 - 2.0 * dawnRaw);
    float midPulse = sin(dawn * 3.14159265);

    vec2 p = vec2((uv.x - 0.5) * aspect, uv.y - 0.5);

    // 1. Deep velvety obsidian-midnight sky smoothly warming into serene Overworld dawn twilight
    vec3 voidDeep = mix(vec3(0.020, 0.029, 0.048), vec3(0.036, 0.054, 0.088), dawn);
    vec3 voidMid = mix(vec3(0.036, 0.056, 0.088), vec3(0.082, 0.122, 0.184), dawn);
    vec3 baseSky = mix(voidDeep, voidMid, clamp(1.0 - uv.y * 0.68 - uv.x * 0.35, 0.0, 1.0));

    // 2. Smooth domain-warped mist: End teal/amethyst -> Overworld morning cerulean & warm golden dawn
    vec2 nebCoord = vec2(uv.x * aspect, uv.y) * 1.65;
    vec2 driftA = vec2(time * 0.006, -time * 0.009);
    vec2 driftB = vec2(-time * 0.004, time * 0.007);
    float warpX = fbm(nebCoord + driftA);
    float warpY = fbm(nebCoord + vec2(5.2, 1.3) + driftB);
    float cloudA = fbm(nebCoord * 1.15 + 0.55 * vec2(warpX, warpY));
    float cloudB = fbm(nebCoord * 1.85 - 0.45 * vec2(warpY, warpX) + vec2(3.4, 8.1));

    float readingQuiet = splitX > 0.15
        ? mix(1.0, 0.44, smoothstep(splitX - 0.08, splitX + 0.14, uv.x))
        : 0.62;

    vec3 mistPrimary = mix(vec3(0.045, 0.255, 0.285), vec3(0.105, 0.255, 0.375), dawn);
    vec3 mistSecondary = mix(vec3(0.185, 0.105, 0.295), vec3(0.325, 0.220, 0.115), dawn);
    vec3 dawnSilver = mix(vec3(0.165, 0.215, 0.285), vec3(0.320, 0.250, 0.155), dawn);

    float tealMask = smoothstep(0.36, 0.84, cloudA) * mix(0.40, 0.46, dawn) * readingQuiet;
    float amethystMask = smoothstep(0.44, 0.88, cloudB) * mix(0.28, 0.34, dawn) * readingQuiet;
    float dawnGlow = smoothstep(0.22, 0.65, progress) * smoothstep(0.95, 0.05, uv.y) * 0.14 * readingQuiet;

    // Soft lower-left golden sunrise horizon bloom emerging as the Overworld awakens
    float horizonDist = length(vec2((uv.x - max(0.18, splitX * 0.48)) * aspect * 0.72, (uv.y - 0.88) * 1.15));
    float horizonWarmth = smoothstep(0.98, 0.16, horizonDist) * dawn * 0.26 * readingQuiet;

    vec3 color = baseSky
        + mistPrimary * tealMask
        + mistSecondary * amethystMask
        + dawnSilver * dawnGlow
        + vec3(0.42, 0.30, 0.16) * horizonWarmth;

    // 3. Illuminated frontispiece aura & expanding astrolabe rings morphing from End starlight to morning sun
    if (splitX > 0.15) {
        vec2 plateCenter = vec2(splitX * 0.5, haloY);
        vec2 dVec = vec2((uv.x - plateCenter.x) * aspect, uv.y - plateCenter.y);
        float d = length(dVec);

        float innerAura = exp(-d * d * 15.0);
        float outerAura = exp(-d * d * 4.2);
        vec3 endAura = mix(vec3(0.16, 0.34, 0.40), vec3(0.32, 0.22, 0.46), 0.38 + 0.16 * sin(time * 0.25));
        vec3 dawnAura = mix(vec3(0.42, 0.34, 0.20), vec3(0.18, 0.34, 0.46), 0.36 + 0.14 * sin(time * 0.25));
        vec3 auraCol = mix(endAura, dawnAura, dawn);
        float auraBoost = 1.0 + midPulse * 0.32;
        color += auraCol * (innerAura * 0.24 + outerAura * 0.11) * auraBoost;

        // Delicate concentric astrolabe arcs expand gently & warm to champagne-gold on awakening
        float angle = atan(dVec.y, dVec.x);
        float shimmerA = 0.58 + 0.42 * sin(angle * 2.0 + time * 0.22);
        float shimmerB = 0.52 + 0.48 * cos(angle * 3.0 - time * 0.16);
        float r1 = mix(0.185, 0.206, dawn) + midPulse * 0.012;
        float r2 = mix(0.232, 0.258, dawn) + midPulse * 0.018;
        float ring1 = smoothstep(0.0022, 0.0004, abs(d - r1)) * (0.12 + midPulse * 0.06) * shimmerA;
        float ring2 = smoothstep(0.0018, 0.0003, abs(d - r2)) * (0.075 + midPulse * 0.04) * shimmerB;
        vec3 ringCol = mix(vec3(0.76, 0.88, 0.94), vec3(0.95, 0.87, 0.72), dawn);
        color += ringCol * (ring1 + ring2);
    }

    // 4. High-DPI crisp pinpoint stars gently softening as first morning dawn breaks
    vec2 starCoord = vec2(uv.x * aspect, uv.y);
    float starCalm = splitX > 0.15
        ? mix(1.0, 0.68, smoothstep(splitX, splitX + 0.16, uv.x))
        : 0.80;
    vec3 stars = vec3(0.0);
    stars += starLayer(starCoord, 20.0, 0.032, time, 1.0) * 0.95;
    stars += starLayer(starCoord, 36.0, 0.020, time, 17.0) * 0.72;
    stars += starLayer(starCoord, 62.0, 0.011, time, 43.0) * 0.48;
    color += stars * starCalm * mix(1.0, 0.52, dawn);

    // 5. Soft cinema edge vignette + sub-LSB dither to prevent 8-bit gradient banding
    float vig = smoothstep(0.54, 1.32, length(p * vec2(0.84, 1.02)));
    color *= (1.0 - vig * 0.34);
    float dither = (hash21(gl_FragCoord.xy) - 0.5) / 255.0;
    color = clamp(color + vec3(dither), 0.0, 1.0);

    fragColor = vec4(color, intensity * tintColor.a) * ColorModulator;
}
