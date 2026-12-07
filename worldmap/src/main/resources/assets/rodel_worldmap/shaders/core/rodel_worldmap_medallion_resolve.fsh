#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

void main() {
    // True 16-tap (4x4 RGSS) analytical supersampling resolve over premultiplied RGBA targets,
    // paired with the Title Screen's signature bold crisp graphic outer contour and a subtle
    // studio drop shadow strictly behind the ink silhouette.
    vec2 dx = dFdx(texCoord0);
    vec2 dy = dFdy(texCoord0);

    vec4 sum = vec4(0.0);
    for (int j = 0; j < 4; j++) {
        float fy = (float(j) + 0.5) * 0.25 - 0.5;
        for (int i = 0; i < 4; i++) {
            float fx = (float(i) + 0.5) * 0.25 - 0.5;
            vec2 off = (fx + fy * 0.16) * dx + (fy - fx * 0.16) * dy;
            sum += texture(Sampler0, texCoord0 + off);
        }
    }
    sum *= (1.0 / 16.0);

    float fgAlpha = clamp(sum.a, 0.0, 1.0);
    vec3 fgRgb = fgAlpha > 0.0005 ? clamp(sum.rgb / fgAlpha, 0.0, 1.0) : vec3(0.0);

    // Bold, crisp, Title-Screen-matched graphic ink outer contour around the entire 3D LEGO figurine!
    // 3 concentric rings (20 angles each) keep the bold stroke 100% solid and razor-smooth at every UI scale.
    float outlineR = 0.021;
    float maxRing = fgAlpha;
    for (int k = 0; k < 20; k++) {
        float ang = float(k) * (6.2831853 / 20.0);
        vec2 dir = vec2(cos(ang), sin(ang)) * outlineR;
        maxRing = max(maxRing, texture(Sampler0, texCoord0 + dir).a);
        maxRing = max(maxRing, texture(Sampler0, texCoord0 + dir * 0.66).a);
        maxRing = max(maxRing, texture(Sampler0, texCoord0 + dir * 0.34).a);
    }
    float outlineAlpha = smoothstep(0.18, 0.72, maxRing);
    vec3 outlineRgb = vec3(0.035, 0.038, 0.052);

    // Subtle grounded studio drop shadow behind the bold ink outline (offset downward in UV space; V=0 is bottom).
    float shadowSum = 0.0;
    vec2 shBase = texCoord0 + vec2(-0.006, 0.026);
    for (int k = 0; k < 8; k++) {
        float ang = float(k) * (6.2831853 / 8.0);
        vec2 d = vec2(cos(ang), sin(ang)) * 0.018;
        shadowSum += texture(Sampler0, shBase + d).a;
    }
    float shadowAlpha = clamp((shadowSum * 0.125) * 0.34, 0.0, 0.34);
    vec3 shadowRgb = vec3(0.02, 0.025, 0.04);

    // Composite: soft drop shadow -> bold ink outer contour -> 16x SSAA 3D glossy LEGO figurine!
    float underAlpha = max(outlineAlpha, shadowAlpha);
    vec3 underRgb = mix(shadowRgb, outlineRgb, outlineAlpha / max(underAlpha, 0.0001));

    float outAlpha = fgAlpha + underAlpha * (1.0 - fgAlpha);
    vec3 outPremul = fgRgb * fgAlpha + underRgb * underAlpha * (1.0 - fgAlpha);
    vec3 outRgb = outAlpha > 0.0005 ? clamp(outPremul / outAlpha, 0.0, 1.0) : vec3(0.0);

    fragColor = vec4(outRgb, clamp(outAlpha, 0.0, 1.0)) * vertexColor * ColorModulator;
}
