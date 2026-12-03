#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec4 tintColor;
layout(location = 1) in vec2 localPos;
layout(location = 2) flat in vec2 halfSize;
layout(location = 3) in vec2 screenUv;
layout(location = 4) flat in vec4 acrylicParams; // x = radius, y = luminosity, z = grain, w = layerOpacity

layout(location = 0) out vec4 fragColor;

float roundedBoxSdf(vec2 p, vec2 b, float r) {
    if (r < -0.01) {
        float cut = min(-r, min(b.x, b.y) * 0.65);
        vec2 dBox = abs(p) - b;
        float boxSdf = max(dBox.x, dBox.y);
        float octSdf = (abs(p.x) + abs(p.y) - (b.x + b.y - cut)) * 0.70710678;
        return max(boxSdf, octSdf);
    }
    float cr = min(r, min(b.x, b.y));
    vec2 q = abs(p) - b + cr;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - cr;
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    float aa = max(length(fwidth(localPos)) * 0.70710678, 0.0005);
    float d = roundedBoxSdf(localPos, halfSize, acrylicParams.x);
    float cov = clamp(0.5 - d / aa, 0.0, 1.0);
    if (cov <= 0.001) {
        discard;
    }

    vec3 blurred = texture(Sampler0, clamp(screenUv, vec2(0.002), vec2(0.998))).rgb;

    // Subtle saturation boost + WinUI/Sprout-style luminosity balancing for vibrant frosted glass.
    float luma = dot(blurred, vec3(0.299, 0.587, 0.114));
    vec3 saturated = mix(vec3(luma), blurred, 1.18);
    vec3 lumBlended = mix(saturated, tintColor.rgb, acrylicParams.y * 0.35);
    vec3 finalRgb = mix(lumBlended, tintColor.rgb, tintColor.a);

    // Subtle anti-banding frosted glass micro-grain.
    float grain = (hash12(floor(gl_FragCoord.xy)) - 0.5) * acrylicParams.z;
    finalRgb = clamp(finalRgb + vec3(grain), 0.0, 1.0);

    float alpha = cov * clamp(acrylicParams.w, 0.0, 1.0);
    if (alpha <= 0.001) {
        discard;
    }
    fragColor = vec4(finalRgb, alpha) * ColorModulator;
}
