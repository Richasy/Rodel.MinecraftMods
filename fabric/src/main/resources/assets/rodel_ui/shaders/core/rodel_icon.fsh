#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 localPos;
layout(location = 2) flat in vec2 pA;
layout(location = 3) flat in vec2 pB;
layout(location = 4) flat in vec2 iconParams; // x = halfStroke, y = kind

layout(location = 0) out vec4 fragColor;

float sdSegment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-6), 0.0, 1.0);
    return length(pa - ba * h);
}

void main() {
    float aa = max(length(fwidth(localPos)) * 0.70710678, 0.01);
    float kind = iconParams.y;
    float halfStroke = iconParams.x;
    float d;
    if (kind < 0.5) {
        // Antialiased rounded-cap vector segment.
        d = sdSegment(localPos, pA, pB) - halfStroke;
    } else if (kind < 1.5) {
        // Antialiased ellipse/circle outline ring (pA = center, pB = rx, ry).
        vec2 q = (localPos - pA) / max(pB, vec2(0.01));
        float len = length(q);
        float avgR = (pB.x + pB.y) * 0.5;
        d = abs(len - 1.0) * avgR - halfStroke;
    } else {
        // Filled disc (pA = center, pB.x = radius).
        d = length(localPos - pA) - pB.x;
    }

    float cov = clamp(0.5 - d / aa, 0.0, 1.0);
    if (cov <= 0.002) {
        discard;
    }
    fragColor = vec4(vertexColor.rgb, vertexColor.a * cov) * ColorModulator;
}
