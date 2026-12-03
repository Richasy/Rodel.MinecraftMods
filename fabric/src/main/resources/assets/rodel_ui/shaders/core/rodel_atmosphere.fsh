#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec4 tintColor;
layout(location = 1) in vec2 uv;
layout(location = 2) flat in vec4 atmosParams; // x = time, y = aspect, z = styleMode, w = intensity
layout(location = 3) flat in vec2 parallax;
layout(location = 4) flat in vec3 accentRgb;

layout(location = 0) out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(234.34, 435.345));
    p += dot(p, p + 34.23);
    return fract(p.x * p.y);
}

// Multi-layer GPU drifting glowing firefly / golden ember particles (zero CPU cost!).
float particleLayer(vec2 coord, float time, float scale, float speed, vec2 parOffset) {
    vec2 p = coord * scale + parOffset;
    p.y += time * speed;
    vec2 id = floor(p);
    vec2 gv = fract(p) - 0.5;

    float h = hash21(id);
    if (h < 0.62) {
        return 0.0;
    }
    float phase = hash21(id + 17.3) * 6.2831;
    vec2 drift = vec2(sin(time * 0.9 + phase) * 0.28, cos(time * 0.7 + phase) * 0.16);
    float dist = length(gv - drift);
    float twinkle = 0.45 + 0.55 * sin(time * (1.8 + h * 2.2) + phase);
    float core = smoothstep(0.085, 0.0, dist);
    float halo = exp(-dist * 10.5) * 0.42;
    return (core + halo) * twinkle;
}

void main() {
    float time = atmosParams.x;
    float aspect = max(0.5, atmosParams.y);
    float mode = atmosParams.z;
    vec2 p = vec2((uv.x - 0.5) * aspect, uv.y - 0.5);

    // 1. Deep cinematic framing vignette + subtle directional mood gradient.
    float distCenter = length(p * vec2(0.82, 1.05));
    float vignette = smoothstep(0.32, 1.18, distCenter);
    float bottomShade = smoothstep(0.42, 1.0, uv.y) * 0.58;
    float topShade = smoothstep(0.30, 0.0, uv.y) * 0.34;
    float leftShade = (mode > 0.5 && mode < 1.5) ? smoothstep(0.52, 0.0, uv.x) * 0.78 : 0.0;

    float darkAlpha = clamp(vignette * 0.62 + bottomShade + topShade + leftShade, 0.0, 0.88) * tintColor.a;
    vec3 baseCol = tintColor.rgb;

    // 2. Hero atmospheric radial halo behind the 3D MINECRAFT poster title + diagonal god-rays.
    vec2 heroCenter = (mode > 0.5 && mode < 1.5) ? vec2(0.24 * aspect, -0.14) : vec2(0.0, -0.22);
    float heroDist = length(p - heroCenter);
    float heroHalo = exp(-heroDist * 2.4) * 0.32;
    float rayAngle = atan(p.y + 0.55, p.x * 0.7);
    float sunRays = pow(0.5 + 0.5 * sin(rayAngle * 7.0 + time * 0.25), 4.0) * smoothstep(0.95, 0.0, uv.y) * 0.08;

    // 3. Subtle geometric cyber grid accent strictly in Obsidian Prism mode (mode == 1).
    float cyberAccent = 0.0;
    if (mode > 0.5 && mode < 1.5) {
        float diagLine = abs((uv.x * 1.15 - uv.y * 0.28) - 0.315);
        cyberAccent = smoothstep(0.0035, 0.0, diagLine) * 0.75 + exp(-diagLine * 55.0) * 0.16;
    }

    // 4. Multi-depth floating glowing fireflies / ember motes!
    vec2 coord = vec2(uv.x * aspect, uv.y);
    float p1 = particleLayer(coord, time, 6.5, 0.11, parallax * 0.14);
    float p2 = particleLayer(coord + vec2(3.7, 1.9), time, 11.0, 0.17, parallax * 0.26) * 0.75;
    float sparks = clamp(p1 + p2, 0.0, 1.3);

    vec3 glowColor = accentRgb * (heroHalo + sunRays + cyberAccent) + mix(accentRgb, vec3(1.0, 0.96, 0.82), 0.55) * sparks * 0.85;
    float outAlpha = clamp(darkAlpha + (heroHalo + sunRays + cyberAccent + sparks * 0.65) * 0.55, 0.0, 0.94);

    vec3 finalRgb = mix(baseCol, glowColor / max(0.25, outAlpha), clamp((heroHalo + cyberAccent + sparks) * 0.7, 0.0, 0.92));
    fragColor = vec4(clamp(finalRgb, 0.0, 1.0), outAlpha) * ColorModulator;
}
