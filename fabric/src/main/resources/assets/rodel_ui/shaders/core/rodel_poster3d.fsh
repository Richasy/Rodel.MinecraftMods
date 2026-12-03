#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform PosterUniforms {
    mat4 MvpMat;
    vec4 LightDir;      // xyz normalized sun direction, w = ambient boost
    vec4 KeyColor;      // rgb warm sun key color, w = lightTheme flag
    vec4 RimColor;      // rgb sky rim light color, w = highContrast flag
    vec4 SweepParams;   // x = sweepPos (-2..2), y = time, z = sweepIntensity, w = unused
};

layout(location = 0) in vec3 worldPos;
layout(location = 1) in vec3 worldNormal;
layout(location = 2) in vec4 baseColor;
layout(location = 3) in vec2 matInfo; // x = materialId (0=stoneFront, 1=stoneBevel, 2=basaltExtrusion, 3=mossCap, 4=plaque), y = seed

layout(location = 0) out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    if (RimColor.w > 0.5) {
        // High-Contrast accessibility mode: crisp flat silhouette.
        vec3 hcCol = matInfo.x > 3.5 ? vec3(1.0, 1.0, 0.0) : (matInfo.x > 1.5 && matInfo.x < 2.5 ? vec3(0.28) : vec3(1.0));
        fragColor = vec4(hcCol, 1.0);
        return;
    }

    vec3 N = normalize(worldNormal);
    vec3 L = normalize(LightDir.xyz);
    vec3 V = normalize(vec3(0.0, 0.15, 1.0));
    vec3 H = normalize(L + V);

    float matId = matInfo.x;
    vec3 albedo = baseColor.rgb;

    if (matId < 0.5) {
        // Front chiseled poster stone: crisp pixel-art grain + subtle horizontal masonry strata.
        vec2 pCell = floor(worldPos.xy * 1.80);
        float pGrain = (hash21(pCell) - 0.5) * 0.08;
        albedo = clamp(albedo + vec3(pGrain), 0.0, 1.0);
    } else if (matId < 1.5) {
        // Bright crisp top rim highlight bevel.
        albedo = min(vec3(1.0), albedo * 1.15);
    } else if (matId < 2.5) {
        // Deep sculpted underside/side extrusion with dramatic depth darkening (sweeping into dark stone shadow!).
        float depthFade = clamp(1.0 + worldPos.z * 0.075, 0.22, 1.0);
        float ribBand = 0.92 + 0.08 * sin(worldPos.z * 2.2);
        albedo *= depthFade * ribBand;
    } else if (matId < 3.5) {
        // Pitch-dark obsidian outer poster contour border (crisp contrast silhouette!).
        fragColor = vec4(vec3(0.055, 0.068, 0.088), 1.0);
        return;
    } else if (matId < 4.5) {
        // Bold golden-ivory JAVA EDITION lettering.
        albedo *= 1.08;
    } else {
        // Glowing emerald/gold subtitle rim accent.
        albedo *= 1.12;
    }

    float ndl = max(dot(N, L), 0.0);
    float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 skyFill = mix(vec3(0.24, 0.28, 0.36), RimColor.rgb, hemi) * LightDir.w;
    float specPower = (matId > 3.5 || (matId > 0.5 && matId < 1.5)) ? 28.0 : 14.0;
    float spec = pow(max(dot(N, H), 0.0), specPower) * ((matId > 0.5 && matId < 1.5) ? 0.52 : 0.16);

    // Periodic diagonal sunlit shimmer sweep across the stone wordmark.
    float diagCoord = worldPos.x * 0.040 - worldPos.y * 0.030;
    float sweepBand = exp(-pow((diagCoord - SweepParams.x) * 4.5, 2.0)) * SweepParams.z;
    float frontFacing = smoothstep(0.15, 0.85, N.z + N.y * 0.4);
    vec3 sweepLight = KeyColor.rgb * sweepBand * frontFacing * (matId > 3.5 ? 0.65 : 0.38);

    vec3 lit = albedo * (skyFill + KeyColor.rgb * ndl * 0.96) + KeyColor.rgb * spec + sweepLight;
    lit = lit / (lit + vec3(0.28)) * 1.28;
    fragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
}
