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

// Subtle 4-level noble Minecraft limestone variation (sculptural carved rock, never busy camouflage!).
float stoneStep(vec2 cell) {
    float n1 = hash21(cell);
    float n2 = hash21(floor(cell * 0.5) + 19.3);
    float v = n1 * 0.35 + n2 * 0.65;
    if (v < 0.22) return -0.055;
    if (v < 0.48) return -0.018;
    if (v < 0.78) return 0.022;
    return 0.055;
}

// Bold chiseled Minecraft stone-brick cracks: wide readable fissures with bright sunlit stone lips!
vec2 boldStoneCracks(vec2 cell, float seed) {
    float courseH = 5.0;
    float rowIdx = floor(cell.y / courseH);
    float jitterY = floor((hash21(vec2(floor(cell.x * 0.3), rowIdx + seed * 0.1)) - 0.5) * 1.4);
    float localY = mod(cell.y + jitterY, courseH);

    float slabW = 8.0 + floor(hash21(vec2(rowIdx, 7.1)) * 4.0);
    float offsetX = floor(hash21(vec2(rowIdx, 3.7)) * slabW);
    float colIdx = floor((cell.x + offsetX) / slabW);
    float jitterX = floor((hash21(vec2(colIdx, floor(cell.y * 0.4))) - 0.5) * 1.2);
    float localX = mod(cell.x + offsetX + jitterX, slabW);

    // Restrained placement (~48% of joints) so bold cracks read like deliberate chiseling, not noise.
    float hOn = step(0.46, hash21(vec2(colIdx * 1.7 + seed, rowIdx * 2.9)));
    float vOn = step(0.48, hash21(vec2(colIdx * 3.3, rowIdx * 1.9 + seed)));

    float hDark = hOn * (1.0 - step(0.95, localY));
    float hLip  = hOn * step(0.95, localY) * (1.0 - step(1.95, localY));
    float vDark = vOn * (1.0 - step(0.95, localX));
    float vLip  = vOn * step(0.95, localX) * (1.0 - step(1.95, localX));

    // Sparse bold weathered fracture chips along major stone courses.
    float diagBand = mod(cell.x + cell.y + floor(seed * 3.0), 26.0);
    float diagMask = step(0.76, hash21(vec2(floor((cell.x + cell.y) / 26.0), floor((cell.x - cell.y) / 6.0))));
    float dDark = diagMask * (1.0 - step(0.95, diagBand));
    float dLip  = diagMask * step(0.95, diagBand) * (1.0 - step(1.95, diagBand));

    float dark = clamp(hDark + vDark + dDark, 0.0, 1.0);
    float lip = clamp((hLip + vLip + dLip) * (1.0 - dark), 0.0, 1.0);
    return vec2(dark, lip);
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
    float seed = matInfo.y;
    if (matId > 2.5 && matId < 3.5) {
        // Deep recessed Creeper face cutout inside 'A'.
        fragColor = vec4(vec3(0.045, 0.048, 0.055), 1.0);
        return;
    }

    vec3 albedo = baseColor.rgb;
    float texel = 0.40;

    if (matId < 0.5) {
        // Authentic chunky Minecraft pixel-block cracked stone front face!
        vec2 cell = floor(worldPos.xy / texel);
        float vertBand = clamp((cell.y + 3.0) / 17.0, 0.0, 1.0);
        albedo *= mix(0.88, 1.12, vertBand);
        albedo += vec3(stoneStep(cell));

        vec2 cracks = boldStoneCracks(cell, seed);
        albedo = mix(albedo, vec3(0.24, 0.23, 0.23), cracks.x * 0.78);
        albedo = mix(albedo, min(vec3(1.0), albedo * 1.24), cracks.y * 0.72);
    } else if (matId < 1.5) {
        // Sculpted pixel-textured left/right 3D stone walls with stepped strata & depth AO!
        vec2 wallCell = floor(vec2(worldPos.z, worldPos.y) / texel);
        albedo += vec3(stoneStep(wallCell) * 0.85);
        float strataCrack = (1.0 - step(0.95, mod(wallCell.y + floor(hash21(vec2(floor(wallCell.x * 0.5), 4.0)) * 2.0), 6.0)))
            * step(0.45, hash21(vec2(floor(wallCell.x * 0.35), floor(wallCell.y / 6.0))));
        albedo = mix(albedo, albedo * 0.42, strataCrack * 0.80);
        float depthAO = clamp(1.0 + worldPos.z * 0.068, 0.40, 1.0);
        albedo *= depthAO;
    } else if (matId < 2.5) {
        // Monumental dark-basalt 3D underside extrusion with authentic blocky stone texture & physical contact AO!
        vec2 botCell = floor(vec2(worldPos.x, worldPos.z) / texel);
        albedo += vec3(stoneStep(botCell) * 0.55);
        float ribCrack = (1.0 - step(0.95, mod(botCell.x, 7.0))) * step(0.42, hash21(vec2(floor(botCell.x / 7.0), floor(botCell.y * 0.25))));
        albedo = mix(albedo, albedo * 0.46, ribCrack * 0.75);
        // Physical contact crease right under the overhanging front rim + smooth rear depth fade.
        float overhangCrease = mix(0.62, 1.0, smoothstep(0.0, -1.6, worldPos.z));
        float depthFade = clamp(1.0 + worldPos.z * 0.075, 0.34, 1.0);
        albedo *= overhangCrease * depthFade;
    } else if (matId < 4.5) {
        // Floating 3D carved stone JAVA EDITION letters with matching chunky stone grain & bold relief!
        vec2 subCell = floor(worldPos.xy / (texel * 0.68));
        float subGrad = clamp((worldPos.y + 4.8) / 2.6, 0.0, 1.0);
        albedo *= mix(0.86, 1.12, subGrad);
        albedo += vec3(stoneStep(subCell) * 0.65);
    } else {
        // Material 5: Crisp 45-degree sculpted bevels: sunlit pale limestone on top/left, bold dark carved border on bottom/right!
        float bevelLight = dot(N, normalize(vec3(-0.32, 0.88, 0.35)));
        if (bevelLight > 0.15) {
            albedo = mix(albedo, vec3(0.97, 0.96, 0.93), smoothstep(0.15, 0.90, bevelLight) * 0.72);
        } else {
            albedo = mix(albedo, vec3(0.16, 0.16, 0.18), smoothstep(0.15, -0.75, bevelLight) * 0.82);
        }
    }

    // Crisp architectural sunlight + cool alpine sky fill (strong tonal readability against any backdrop!).
    float ndl = max(dot(N, L), 0.0);
    float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 skyFill = mix(vec3(0.32, 0.36, 0.42), vec3(0.76, 0.76, 0.74), hemi);
    vec3 lit = albedo * (skyFill * 0.60 + KeyColor.rgb * ndl * 0.70);

    // Crisp rim specular strictly on upper/left 45-degree beveled edges.
    if (matId > 4.5 && N.y > 0.1) {
        float spec = pow(max(dot(N, H), 0.0), 26.0);
        lit += KeyColor.rgb * spec * 0.38;
    }

    // Restrained sunlit diagonal shimmer sweeping gently across the stone every ~7 seconds.
    float diagCoord = worldPos.x * 0.034 - worldPos.y * 0.022;
    float sweepBand = exp(-pow((diagCoord - SweepParams.x) * 4.5, 2.0)) * SweepParams.z;
    lit += vec3(1.0, 0.96, 0.88) * sweepBand * smoothstep(0.3, 0.95, N.z) * 0.13;

    fragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
}
