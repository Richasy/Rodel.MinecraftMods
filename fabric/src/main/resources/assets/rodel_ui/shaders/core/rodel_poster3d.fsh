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

    // Procedural chiseled stone block micro-texture & cracks on voxel scale.
    vec2 cell = floor(worldPos.xy * 1.85 + vec2(matInfo.y * 3.1));
    float stoneGrain = (hash21(cell) - 0.5) * 0.14;
    vec2 fineCell = floor(worldPos.xy * 5.2);
    float microGrain = (hash21(fineCell) - 0.5) * 0.07;

    // Subtle horizontal masonry strata + carved cracks on front stone face.
    float brickSeam = smoothstep(0.06, 0.0, abs(fract(worldPos.y * 0.55) - 0.5)) * 0.10;
    float matId = matInfo.x;

    vec3 albedo = baseColor.rgb;
    if (matId < 0.5) {
        // Front stone face: cool-warm carved granite with subtle poster-style tonal gradient from top to bottom.
        float vertGrad = clamp((worldPos.y + 3.2) / 6.5, 0.0, 1.0);
        albedo *= mix(0.84, 1.12, vertGrad);
        albedo += vec3(stoneGrain + microGrain - brickSeam);
    } else if (matId < 1.5) {
        // Chamfered 45-degree bright rim bevel.
        albedo += vec3(microGrain * 0.5);
    } else if (matId < 2.5) {
        // Deep Z-extruded dark basalt/deepslate wall with depth ambient occlusion.
        float depthAo = clamp(1.0 + worldPos.z * 0.20, 0.42, 1.0);
        albedo *= depthAo;
        albedo += vec3(stoneGrain * 0.6);
    } else if (matId < 3.5) {
        // Lush mossy-grass cap blocks along the upper letter shoulders.
        albedo += vec3(microGrain * 0.7, stoneGrain * 0.9, microGrain * 0.4);
    } else {
        // Chiseled emerald/gold JAVA EDITION plaque.
        albedo += vec3(microGrain * 0.35);
    }

    // Hemisphere + directional sunlight + subtle golden specular highlight.
    float ndl = max(dot(N, L), 0.0);
    float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 skyFill = mix(vec3(0.16, 0.21, 0.26), RimColor.rgb, hemi) * LightDir.w;
    float specPower = (matId > 3.5 || (matId > 0.5 && matId < 1.5)) ? 32.0 : 12.0;
    float spec = pow(max(dot(N, H), 0.0), specPower) * ((matId > 0.5 && matId < 1.5) ? 0.42 : 0.18);

    // Periodic diagonal sunlit shimmer sweep across the sculpted stone front & bevels.
    float diagCoord = worldPos.x * 0.042 - worldPos.y * 0.032;
    float sweepBand = exp(-pow((diagCoord - SweepParams.x) * 4.8, 2.0)) * SweepParams.z;
    float frontFacing = smoothstep(0.1, 0.85, N.z + N.y * 0.5);
    vec3 sweepLight = KeyColor.rgb * sweepBand * frontFacing * (matId > 3.5 ? 0.55 : 0.32);

    vec3 lit = albedo * (skyFill + KeyColor.rgb * ndl * 0.92) + KeyColor.rgb * spec + sweepLight;

    // Gentle filmic tone-curve to preserve bright bevel highlights without clipping.
    lit = lit / (lit + vec3(0.32)) * 1.32;
    fragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
}
