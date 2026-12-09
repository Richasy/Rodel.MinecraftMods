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
    // Exact 16-tap (4x4 Gaussian-weighted) supersampling for 256x256 -> 64x64 cell bake.
    // Using exact 1/64 step avoids backend dFdx/dFdy sign differences between Vulkan and OpenGL.
    const float cellStep = 1.0 / 64.0;
    vec4 sum = vec4(0.0);
    float wSum = 0.0;
    for (int j = 0; j < 4; j++) {
        float fy = (float(j) + 0.5) * 0.25 - 0.5;
        for (int i = 0; i < 4; i++) {
            float fx = (float(i) + 0.5) * 0.25 - 0.5;
            vec2 off = vec2(fx, fy) * cellStep;
            float w = exp(-(fx * fx + fy * fy) * 2.2);
            vec2 sampleUv = texCoord0 + off;
            if (sampleUv.x >= 0.0 && sampleUv.x <= 1.0 && sampleUv.y >= 0.0 && sampleUv.y <= 1.0) {
                sum += texture(Sampler0, sampleUv) * w;
                wSum += w;
            }
        }
    }
    sum = wSum > 0.0001 ? (sum / wSum) : vec4(0.0);

    float fgAlpha = clamp(sum.a, 0.0, 1.0);
    vec3 fgRgb = fgAlpha > 0.0005 ? clamp(sum.rgb / fgAlpha, 0.0, 1.0) : vec3(0.0);

    float outlineR = max(Params.x, 0.001);
    float shadowStrength = clamp(Params.y, 0.0, 0.5);
    bool highContrast = Params.z > 0.5;

    // Smooth Euclidean Distance-Field anti-aliased graphic ink contour (zero jagged teeth):
    // Scans 6 staggered concentric rings x 24 directions with bilinear coverage refinement to
    // recover continuous radial distance, then applies an exact Nyquist AA ramp.
    float aaWidth = 1.40 * cellStep;
    float searchMax = outlineR + aaWidth;
    float ringStep = searchMax / 6.0;
    float minDist = searchMax + ringStep;
    if (fgAlpha > 0.985) {
        minDist = 0.0;
    } else {
        if (fgAlpha > 0.02) {
            minDist = min(minDist, (1.0 - fgAlpha) * cellStep);
        }
        for (int ring = 1; ring <= 6; ring++) {
            float r = float(ring) * ringStep;
            float phase = (ring % 2 == 0) ? 0.5 : 0.0;
            for (int k = 0; k < 24; k++) {
                float ang = (float(k) + phase) * (6.2831853 / 24.0);
                vec2 suv = texCoord0 + vec2(cos(ang), sin(ang)) * r;
                if (suv.x >= 0.0 && suv.x <= 1.0 && suv.y >= 0.0 && suv.y <= 1.0) {
                    float sa = texture(Sampler0, suv).a;
                    if (sa > 0.05) {
                        float refined = max(0.0, r - (sa - 0.5) * ringStep);
                        minDist = min(minDist, refined);
                    }
                }
            }
        }
    }
    float outlineAlpha = max(fgAlpha, 1.0 - smoothstep(outlineR - aaWidth, outlineR + aaWidth, minDist));
    vec3 outlineRgb = highContrast ? vec3(1.0) : vec3(0.030, 0.036, 0.052) * max(Params.w, 1.0);

    // Subtle grounded studio drop shadow strictly behind the crisp graphic ink contour.
    float shadowAlpha = 0.0;
    if (!highContrast && shadowStrength > 0.002) {
        float shadowSum = 0.0;
        vec2 shBase = texCoord0 + vec2(-0.008, 0.026);
        for (int k = 0; k < 8; k++) {
            float ang = float(k) * (6.2831853 / 8.0);
            vec2 shUv = shBase + vec2(cos(ang), sin(ang)) * 0.018;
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
