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
    float aspect = max(0.5, atmosParams.y);
    float mode = atmosParams.z;
    vec2 p = vec2((uv.x - 0.5) * aspect, uv.y - 0.5);

    // Restrained, gallery-grade photographic scrims — preserves natural Minecraft world colors
    // while giving editorial typography effortless legibility (zero neon lasers, zero particle spam!).
    float distCenter = length(p * vec2(0.75, 0.98));
    float vignette = smoothstep(0.38, 1.25, distCenter) * 0.42;

    float directional = 0.0;
    if (mode > 3.5) {
        // Mode 4 (FULLSCREEN_DISSOLVE): smoothly dissolves full-screen veil back to clear vista.
        float e = clamp(atmosParams.w, 0.0, 1.0);
        directional = mix(0.80, 0.66, smoothstep(0.22, 0.60, uv.x)) * e;
    } else if (mode > 2.5) {
        // Mode 3 (FULLSCREEN_EXPAND): smoothly expands the left editorial veil across the entire viewport.
        float e = clamp(atmosParams.w, 0.0, 1.0);
        float leftScrim = (1.0 - smoothstep(0.0, 0.54, uv.x)) * 0.80 + smoothstep(0.78, 1.0, uv.y) * 0.18;
        float fullScrim = mix(0.80, 0.66, smoothstep(0.22, 0.60, uv.x));
        directional = mix(leftScrim, fullScrim, e);
    } else if (mode < 0.5) {
        // Mode 0 (MONUMENT_CENTER): soft bottom & top theatrical framing, open luminous center sky.
        directional = smoothstep(0.45, 1.0, uv.y) * 0.68 + (1.0 - smoothstep(0.0, 0.24, uv.y)) * 0.22;
    } else if (mode < 1.5) {
        // Mode 1 (SWISS_EDITORIAL): smooth soft-feathered left editorial veil fading cleanly to 0 by x=0.52.
        directional = (1.0 - smoothstep(0.0, 0.54, uv.x)) * 0.80 + smoothstep(0.78, 1.0, uv.y) * 0.18;
    } else {
        // Mode 2 (GALLERY_STAGE): almost completely untouched upper gallery vista, subtle bottom grounding.
        directional = smoothstep(0.68, 1.0, uv.y) * 0.42 + (1.0 - smoothstep(0.0, 0.20, uv.y)) * 0.16;
    }

    float alpha = clamp(vignette + directional, 0.0, 0.86) * tintColor.a;
    fragColor = vec4(tintColor.rgb, alpha) * ColorModulator;
}
