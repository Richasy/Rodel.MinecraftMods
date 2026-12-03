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
    if (matId > 2.5 && matId < 3.5) {
        // Crisp dark obsidian contact contour & Creeper cutout.
        fragColor = vec4(vec3(0.055, 0.050, 0.048), 1.0);
        return;
    }

    vec3 albedo = baseColor.rgb;
    float fw = max(length(fwidth(worldPos.xy)), 0.015);

    if (matId < 0.5) {
        // Clean warm light-stone front face with crisp analytical fwidth chiseled masonry stone joints
        // matching classic Minecraft promotional title stone carving (zero muddy speckle!).
        float vertGrad = clamp((worldPos.y + 1.6) / 6.8, 0.0, 1.0);
        albedo *= mix(0.89, 1.08, vertGrad);

        // Staggered chiseled ashlar stone masonry courses (clean straight grooves + 1px sunlit catch bevel).
        float courseH = 1.95;
        float rowIdx = floor(worldPos.y / courseH);
        float rowLocalY = fract(worldPos.y / courseH) * courseH;
        float brickW = 3.2 + hash21(vec2(rowIdx, 7.1)) * 1.6;
        float offsetX = hash21(vec2(rowIdx, 3.7)) * brickW;
        float colIdx = floor((worldPos.x + offsetX) / brickW);
        float colLocalX = fract((worldPos.x + offsetX) / brickW) * brickW;

        // Per-slab subtle warm/cool stone block tone variation.
        float slabTone = (hash21(vec2(colIdx, rowIdx)) - 0.5) * 0.075;
        albedo += vec3(slabTone);

        // Only carve joints on ~55% of masonry edges so cracks feel sculptural and restrained, not busy!
        float hActive = step(0.42, hash21(vec2(colIdx * 1.3, rowIdx * 2.1)));
        float vActive = step(0.38, hash21(vec2(colIdx * 3.7, rowIdx * 1.9)));

        float grooveW = max(fw * 1.35, 0.075);
        float hDark = hActive * smoothstep(grooveW, 0.0, rowLocalY);
        float hLight = hActive * smoothstep(grooveW, 0.0, abs(rowLocalY - grooveW * 1.25));
        float vDark = vActive * smoothstep(grooveW, 0.0, colLocalX);
        float vLight = vActive * smoothstep(grooveW, 0.0, abs(colLocalX - grooveW * 1.25));

        float grooveDark = clamp(hDark + vDark, 0.0, 1.0);
        float grooveLight = clamp((hLight + vLight) * (1.0 - grooveDark), 0.0, 1.0);
        albedo = mix(albedo, albedo * 0.56, grooveDark * 0.85);
        albedo = mix(albedo, min(vec3(1.0), albedo * 1.22), grooveLight * 0.72);

        // Crisp subtle bright top-edge rim along the very top of the wordmark.
        float topEdge = smoothstep(0.18, 0.0, abs(worldPos.y - 5.15));
        albedo = mix(albedo, vec3(0.97, 0.96, 0.95), topEdge * 0.45);
    } else if (matId < 1.5) {
        // Medium warm stone left/right 3D extruded wall with clean depth shading.
        float depthFade = clamp(1.0 + worldPos.z * 0.055, 0.50, 1.0);
        albedo *= depthFade;
    } else if (matId < 2.5) {
        // Deep sculpted 3D underside stone extrusion (clean warm dark taupe gradient deepening into Z!).
        float depthFade = clamp(1.0 + worldPos.z * 0.085, 0.36, 1.0);
        albedo *= depthFade;
    } else {
        // Floating 3D light-stone JAVA EDITION letters: crisp vertical tone gradient.
        float subGrad = clamp((worldPos.y + 4.3) / 2.2, 0.0, 1.0);
        albedo *= mix(0.90, 1.06, subGrad);
    }

    // Clean, gallery-grade architectural stone lighting (soft key + gentle sky bounce, zero plastic glare!).
    float ndl = max(dot(N, L), 0.0);
    float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 skyFill = mix(vec3(0.42, 0.40, 0.39), vec3(0.70, 0.69, 0.68), hemi);
    vec3 lit = albedo * (skyFill * 0.62 + KeyColor.rgb * ndl * 0.64);

    // Subtle restrained sunlit sweep across the carved stone face every ~6s.
    float diagCoord = worldPos.x * 0.036 - worldPos.y * 0.024;
    float sweepBand = exp(-pow((diagCoord - SweepParams.x) * 4.5, 2.0)) * SweepParams.z;
    lit += vec3(0.98, 0.96, 0.92) * sweepBand * smoothstep(0.3, 0.95, N.z) * 0.14;

    fragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
}
