#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) flat in vec4 fillCol;
layout(location = 1) in vec2 localPos;
layout(location = 2) flat in vec2 halfSize;
layout(location = 3) flat in vec2 pointerLocal;
layout(location = 4) flat in vec4 borderCol;
layout(location = 5) flat in vec4 revealParams; // x = cornerRadius, y = borderWidth, z = borderLightR, w = fillLightR
layout(location = 6) flat in float pressBloom;

layout(location = 0) out vec4 fragColor;

float roundedBoxSdf(vec2 p, vec2 b, float r) {
    if (r < -0.01) {
        float cut = min(-r, min(b.x, b.y) * 0.65);
        vec2 dBox = abs(p) - b;
        float boxSdf = max(dBox.x, dBox.y);
        float octSdf = (abs(p.x) + abs(p.y) - (b.x + b.y - cut)) * 0.70710678;
        return max(boxSdf, octSdf);
    }
    float clampedR = min(max(r, 0.0), min(b.x, b.y));
    vec2 q = abs(p) - b + clampedR;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - clampedR;
}

vec4 blendOver(vec4 dst, vec4 src) {
    float outA = src.a + dst.a * (1.0 - src.a);
    if (outA <= 0.0001) {
        return vec4(0.0);
    }
    vec3 outRgb = (src.rgb * src.a + dst.rgb * dst.a * (1.0 - src.a)) / outA;
    return vec4(outRgb, outA);
}

void main() {
    float radius = revealParams.x;
    float borderWidth = revealParams.y;
    float borderR = max(revealParams.z, 1.0);
    float fillR = max(revealParams.w, 1.0);

    // One device pixel in local logical units for resolution-independent antialiasing.
    float aa = max(length(fwidth(localPos)) * 0.70710678, 0.0005);
    float dOuter = roundedBoxSdf(localPos, halfSize, radius);
    float outerCov = clamp(0.5 - dOuter / aa, 0.0, 1.0);
    if (outerCov <= 0.0) {
        discard;
    }

    float dist = length(localPos - pointerLocal);

    // 1. Soft radial interior surface spotlight (RevealBackgroundBrush) + subtle click pulse ring.
    vec4 surfaceLight = vec4(0.0);
    if (fillCol.a > 0.001) {
        float t = 1.0 - clamp(dist / fillR, 0.0, 1.0);
        float fillFalloff = t > 0.0001 ? pow(t, 2.1) : 0.0;

        float pulseBoost = 0.0;
        if (pressBloom > 0.01) {
            float ringRadius = fillR * (0.22 + 0.58 * (1.0 - pressBloom));
            float ringBand = max(12.0, fillR * 0.16);
            float ringDist = abs(dist - ringRadius);
            float ringMask = 1.0 - smoothstep(0.0, ringBand, ringDist);
            pulseBoost = pressBloom * (0.35 * fillFalloff + 0.55 * ringMask);
        }

        float fillAlpha = clamp(fillCol.a * (fillFalloff + pulseBoost), 0.0, 1.0);
        if (fillAlpha > 0.0005) {
            surfaceLight = vec4(fillCol.rgb, fillAlpha);
        }
    }

    // 2. Diffused radial perimeter edge illumination (RevealBorderBrush).
    vec4 outCol = surfaceLight;
    if (borderWidth > 0.0 && borderCol.a > 0.001) {
        vec2 innerHalf = max(halfSize - vec2(borderWidth), vec2(0.0));
        float innerR = radius < -0.01
            ? min(0.0, radius + borderWidth * 0.65)
            : max(0.0, radius - borderWidth);
        float dInner = roundedBoxSdf(localPos, innerHalf, innerR);
        float innerCov = clamp(0.5 - dInner / aa, 0.0, 1.0);
        float borderMask = clamp(1.0 - innerCov, 0.0, 1.0);

        if (borderMask > 0.001) {
            float b = 1.0 - clamp(dist / borderR, 0.0, 1.0);
            float bFalloff = b > 0.0001 ? pow(b, 2.5) : 0.0;
            if (pressBloom > 0.01) {
                bFalloff = min(1.0, bFalloff * (1.0 + pressBloom * 0.35));
            }
            float borderAlpha = borderCol.a * bFalloff * borderMask;
            if (borderAlpha > 0.0005) {
                outCol = blendOver(outCol, vec4(borderCol.rgb, borderAlpha));
            }
        }
    }

    vec4 finalColor = vec4(outCol.rgb, outCol.a * outerCov) * ColorModulator;
    if (finalColor.a <= 0.001) {
        discard;
    }
    fragColor = finalColor;
}
