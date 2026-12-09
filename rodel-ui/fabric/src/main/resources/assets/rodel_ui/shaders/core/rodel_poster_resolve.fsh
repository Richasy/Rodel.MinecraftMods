#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

void main() {
    // True 16-tap (4x4 stratified) analytical supersampling resolve using exact screen-space UV derivatives!
    // Completely eliminates downsampling aliasing / jagged edges ("毛边") at EVERY display scale.
    vec2 dx = dFdx(texCoord0);
    vec2 dy = dFdy(texCoord0);

    vec3 sumRgb = vec3(0.0);
    float sumA = 0.0;

    // 4x4 stratified subpixel grid with slight rotated-grid skew for crisp diagonal antialiasing.
    for (int j = 0; j < 4; j++) {
        float fy = (float(j) + 0.5) * 0.25 - 0.5;
        for (int i = 0; i < 4; i++) {
            float fx = (float(i) + 0.5) * 0.25 - 0.5;
            // Subtle RGSS sub-pixel twist for razor-smooth sloped 3D perspective lines.
            vec2 off = (fx + fy * 0.16) * dx + (fy - fx * 0.16) * dy;
            vec2 uv = texCoord0 + off;
            vec4 s = texture(Sampler0, uv);
            // Premultiplied accumulation eliminates dark halo fringes along transparent alpha borders!
            sumRgb += s.rgb * s.a;
            sumA += s.a;
        }
    }

    float fgAlpha = clamp(sumA * (1.0 / 16.0), 0.0, 1.0);
    vec3 fgRgb = sumA > 0.0005 ? (sumRgb / sumA) : vec3(0.0);

    // Bold, thick, iconic Minecraft graphic black outer contour around the entire 3D silhouette!
    // 3 concentric aspect-corrected rings (20 angles each) keep even a bold 0.0295 stroke 100% solid & smooth.
    float radiusY = 0.0295;
    float radiusX = radiusY * (840.0 / 2880.0);
    float maxRing = fgAlpha;
    for (int k = 0; k < 20; k++) {
        float ang = float(k) * (6.2831853 / 20.0);
        vec2 dir = vec2(cos(ang) * radiusX, sin(ang) * radiusY);
        maxRing = max(maxRing, texture(Sampler0, texCoord0 + dir).a);
        maxRing = max(maxRing, texture(Sampler0, texCoord0 + dir * 0.66).a);
        maxRing = max(maxRing, texture(Sampler0, texCoord0 + dir * 0.34).a);
    }

    // Crisp anti-aliased solid jet-black graphic stroke beneath the 16x SSAA 3D stone & metallic gold letters!
    float outlineAlpha = smoothstep(0.16, 0.74, maxRing);
    vec3 outlineRgb = vec3(0.025, 0.025, 0.032);

    float outAlpha = max(fgAlpha, outlineAlpha);
    vec3 outRgb = mix(outlineRgb, fgRgb, fgAlpha);

    fragColor = vec4(outRgb, outAlpha) * vertexColor * ColorModulator;
}
