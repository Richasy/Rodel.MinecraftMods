#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Sampler0;

layout(std140) uniform VitalsBakeParams {
    // x = outline radius in scratch UV, y = shadow alpha, z = highContrast flag, w = outline luma
    vec4 Params;
};

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

void main() {
    // Exact analytical 16-tap (4x4 RGSS) supersampling for 192x192 -> 64x64 cell bake.
    // Using exact 1/64 step avoids backend dFdx/dFdy sign differences between Vulkan and OpenGL.
    const float cellStep = 1.0 / 64.0;
    vec4 sum = vec4(0.0);
    for (int j = 0; j < 4; j++) {
        float fy = (float(j) + 0.5) * 0.25 - 0.5;
        for (int i = 0; i < 4; i++) {
            float fx = (float(i) + 0.5) * 0.25 - 0.5;
            vec2 off = vec2(fx + fy * 0.16, fy - fx * 0.16) * cellStep;
            vec2 sampleUv = texCoord0 + off;
            if (sampleUv.x >= 0.0 && sampleUv.x <= 1.0 && sampleUv.y >= 0.0 && sampleUv.y <= 1.0) {
                sum += texture(Sampler0, sampleUv);
            }
        }
    }
    sum *= (1.0 / 16.0);

    float fgAlpha = clamp(sum.a, 0.0, 1.0);
    vec3 fgRgb = fgAlpha > 0.0005 ? clamp(sum.rgb / fgAlpha, 0.0, 1.0) : vec3(0.0);

    float outlineR = max(Params.x, 0.001);
    float shadowStrength = clamp(Params.y, 0.0, 0.5);
    bool highContrast = Params.z > 0.5;

    // Bold, solid, World-Map-Minimap-matched graphic ink outer contour:
    // 3 concentric rings x 24 angles guarantee a 100% gap-free chunky miniature figurine outline.
    float maxRing = fgAlpha;
    for (int k = 0; k < 24; k++) {
        float ang = float(k) * (6.2831853 / 24.0);
        vec2 dir = vec2(cos(ang), sin(ang)) * outlineR;
        vec2 uvOuter = texCoord0 + dir;
        if (uvOuter.x >= 0.0 && uvOuter.x <= 1.0 && uvOuter.y >= 0.0 && uvOuter.y <= 1.0) {
            maxRing = max(maxRing, texture(Sampler0, uvOuter).a);
        }
        vec2 uvMid = texCoord0 + dir * 0.66;
        if (uvMid.x >= 0.0 && uvMid.x <= 1.0 && uvMid.y >= 0.0 && uvMid.y <= 1.0) {
            maxRing = max(maxRing, texture(Sampler0, uvMid).a);
        }
        vec2 uvInner = texCoord0 + dir * 0.34;
        if (uvInner.x >= 0.0 && uvInner.x <= 1.0 && uvInner.y >= 0.0 && uvInner.y <= 1.0) {
            maxRing = max(maxRing, texture(Sampler0, uvInner).a);
        }
    }
    float outlineAlpha = smoothstep(0.16, 0.68, maxRing);
    vec3 outlineRgb = highContrast ? vec3(1.0) : vec3(0.028, 0.032, 0.048) * max(Params.w, 1.0);

    // Subtle grounded studio drop shadow strictly behind the crisp graphic ink contour.
    float shadowAlpha = 0.0;
    if (!highContrast && shadowStrength > 0.002) {
        float shadowSum = 0.0;
        vec2 shBase = texCoord0 + vec2(-0.012, 0.038);
        for (int k = 0; k < 8; k++) {
            float ang = float(k) * (6.2831853 / 8.0);
            vec2 shUv = shBase + vec2(cos(ang), sin(ang)) * 0.022;
            if (shUv.x >= 0.0 && shUv.x <= 1.0 && shUv.y >= 0.0 && shUv.y <= 1.0) {
                shadowSum += texture(Sampler0, shUv).a;
            }
        }
        shadowAlpha = clamp((shadowSum * 0.125) * shadowStrength, 0.0, shadowStrength);
    }
    vec3 shadowRgb = vec3(0.015, 0.020, 0.032);

    // Composite premultiplied output directly into the RGBA8_UNORM atlas cell.
    float underAlpha = max(outlineAlpha, shadowAlpha);
    vec3 underRgb = mix(shadowRgb, outlineRgb, outlineAlpha / max(underAlpha, 0.0001));

    float outAlpha = clamp(fgAlpha + underAlpha * (1.0 - fgAlpha), 0.0, 1.0);
    vec3 outPremul = clamp(fgRgb * fgAlpha + underRgb * underAlpha * (1.0 - fgAlpha), 0.0, 1.0);

    fragColor = vec4(outPremul * vertexColor.rgb * vertexColor.a, outAlpha * vertexColor.a);
}
