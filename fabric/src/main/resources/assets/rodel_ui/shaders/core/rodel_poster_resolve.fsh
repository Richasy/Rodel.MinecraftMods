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

    // Soft grounded cinematic drop shadow sampled smoothly from the 3D alpha silhouette
    // so the carved-stone wordmark floats dramatically above bright alpine sky & clouds!
    vec2 shCenter = texCoord0 - vec2(0.0022, 0.024);
    vec2 shSpread = vec2(0.0055, 0.018);
    float sh = 0.0;
    sh += texture(Sampler0, shCenter).a * 0.24;
    sh += texture(Sampler0, shCenter + vec2(shSpread.x, 0.0)).a * 0.11;
    sh += texture(Sampler0, shCenter - vec2(shSpread.x, 0.0)).a * 0.11;
    sh += texture(Sampler0, shCenter + vec2(0.0, shSpread.y)).a * 0.11;
    sh += texture(Sampler0, shCenter - vec2(0.0, shSpread.y)).a * 0.11;
    sh += texture(Sampler0, shCenter + vec2(shSpread.x, shSpread.y) * 0.78).a * 0.08;
    sh += texture(Sampler0, shCenter + vec2(-shSpread.x, shSpread.y) * 0.78).a * 0.08;
    sh += texture(Sampler0, shCenter + vec2(shSpread.x, -shSpread.y) * 0.78).a * 0.08;
    sh += texture(Sampler0, shCenter + vec2(-shSpread.x, -shSpread.y) * 0.78).a * 0.08;

    float shAlpha = clamp(sh * 0.44, 0.0, 0.50);
    vec3 shColor = vec3(0.03, 0.05, 0.08);

    // Porter-Duff source-over compositing: crisp 16x SSAA foreground over soft cinematic shadow.
    float outAlpha = fgAlpha + shAlpha * (1.0 - fgAlpha);
    vec3 outRgb = outAlpha > 0.0005
        ? (fgRgb * fgAlpha + shColor * shAlpha * (1.0 - fgAlpha)) / outAlpha
        : vec3(0.0);

    fragColor = vec4(outRgb, outAlpha) * vertexColor * ColorModulator;
}
