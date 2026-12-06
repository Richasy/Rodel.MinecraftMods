#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0; // Blur1 (~4px, half-res downsample)
uniform sampler2D Sampler1; // Blur2 (~12px, quarter-res downsample)

layout(location = 0) in vec4 tintColor;
layout(location = 1) in vec2 localPos;
layout(location = 2) flat in vec2 halfSize;
layout(location = 3) in vec2 screenUv;
layout(location = 4) flat in vec4 hudBlurParams; // x = featherPx, y = blurStrength, z = isLight, w = layerOpacity

layout(location = 0) out vec4 fragColor;

float Q(float x) {
    x = clamp(x, 0.0, 1.0);
    return x * x * x * (x * (6.0 * x - 15.0) + 10.0);
}

float ignDither(vec2 px) {
    return fract(52.9829189 * fract(dot(px, vec2(0.06711056, 0.00583715))));
}

vec3 adjustSaturation(vec3 c, float sat) {
    float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));
    return mix(vec3(luma), c, sat);
}

void main() {
    float featherPx = max(hudBlurParams.x, 1.0);
    float blurStrength = clamp(hudBlurParams.y, 0.0, 1.0);
    float isLight = hudBlurParams.z;
    float layerOpacity = clamp(hudBlurParams.w, 0.0, 1.0);

    // 0px sharp inner box core with smooth radial distance feather outward.
    vec2 q = abs(localPos) - halfSize;
    float d = min(max(q.x, q.y), 0.0) + length(max(q, 0.0));
    float t = clamp(1.0 - max(d, 0.0) / featherPx, 0.0, 1.0);

    // Single unified C2 quintic envelope ensures alpha, blur radius, and tint ramp monotonically
    // together from 0 at the outer feather edge to full strength at the content core (zero halo rings).
    float u = Q(t);
    float a = layerOpacity * u;
    if (a <= 0.002) {
        discard;
    }

    float k = Q(clamp((t - 0.15) / 0.85, 0.0, 1.0)) * blurStrength;
    vec2 uv = clamp(screenUv, vec2(0.002), vec2(0.998));
    vec3 b1 = texture(Sampler0, uv).rgb;
    vec3 b2 = texture(Sampler1, uv).rgb;
    vec3 blurred = mix(b1, b2, k);

    // Theme-calibrated vibrancy and tint so sunlit foliage never stains porcelain light surfaces.
    // Keeping tintBlend tied smoothly near tintColor.a lets hardware SRC_ALPHA blending modulate
    // both blur and tint in lockstep via 'a', eliminating outer-rim brightness steps.
    vec3 glass;
    if (isLight < 0.5) {
        vec3 vibrant = adjustSaturation(blurred, mix(1.0, 1.08, u));
        float tintBlend = clamp(tintColor.a * mix(0.88, 1.0, u), 0.0, 0.80);
        glass = mix(vibrant, tintColor.rgb, tintBlend);
    } else {
        vec3 calibrated = adjustSaturation(blurred, mix(1.0, 0.72, u));
        float tintBlend = clamp(tintColor.a * mix(0.88, 1.0, u), 0.0, 0.72);
        glass = mix(calibrated, tintColor.rgb, tintBlend);
    }

    // 1/255 Interleaved Gradient Noise micro-dither eliminates 8-bit feather banding.
    float dither = (ignDither(gl_FragCoord.xy) - 0.5) / 255.0;
    glass += vec3(dither);

    fragColor = vec4(clamp(glass, 0.0, 1.0), a) * ColorModulator;
}
