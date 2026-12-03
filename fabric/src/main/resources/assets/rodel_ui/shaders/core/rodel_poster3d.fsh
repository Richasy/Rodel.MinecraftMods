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
        // Deep recessed Creeper face cutout inside 'A'.
        fragColor = vec4(vec3(0.055, 0.058, 0.064), 1.0);
        return;
    }

    vec3 albedo = baseColor.rgb;
    float fw = max(length(fwidth(worldPos.xy)), 0.012);

    if (matId < 0.5) {
        // Architectural carved limestone front face with restrained chiseled ashlar masonry
        // and ultra-subtle micro-grain stone patina (clean, crisp, sculptural).
        float vertGrad = clamp((worldPos.y + 1.8) / 7.2, 0.0, 1.0);
        albedo *= mix(0.90, 1.10, vertGrad);

        // Restrained ashlar stone masonry joints (analytical fwidth AA, zero aliasing).
        float courseH = 2.05;
        float rowIdx = floor(worldPos.y / courseH);
        float rowLocalY = fract(worldPos.y / courseH) * courseH;
        float brickW = 3.3 + hash21(vec2(rowIdx, 7.1)) * 1.7;
        float offsetX = hash21(vec2(rowIdx, 3.7)) * brickW;
        float colIdx = floor((worldPos.x + offsetX) / brickW);
        float colLocalX = fract((worldPos.x + offsetX) / brickW) * brickW;

        float slabTone = (hash21(vec2(colIdx, rowIdx)) - 0.5) * 0.065;
        albedo += vec3(slabTone, slabTone * 0.96, slabTone * 0.88);

        float hActive = step(0.45, hash21(vec2(colIdx * 1.3, rowIdx * 2.1)));
        float vActive = step(0.42, hash21(vec2(colIdx * 3.7, rowIdx * 1.9)));

        float grooveW = max(fw * 1.25, 0.065);
        float hDark = hActive * smoothstep(grooveW, 0.0, rowLocalY);
        float hLight = hActive * smoothstep(grooveW, 0.0, abs(rowLocalY - grooveW * 1.25));
        float vDark = vActive * smoothstep(grooveW, 0.0, colLocalX);
        float vLight = vActive * smoothstep(grooveW, 0.0, abs(colLocalX - grooveW * 1.25));

        float grooveDark = clamp(hDark + vDark, 0.0, 1.0);
        float grooveLight = clamp((hLight + vLight) * (1.0 - grooveDark), 0.0, 1.0);
        albedo = mix(albedo, albedo * 0.60, grooveDark * 0.78);
        albedo = mix(albedo, min(vec3(1.0), albedo * 1.18), grooveLight * 0.65);
    } else if (matId < 1.5) {
        // Medium sculpted stone left/right 3D extruded wall with clean depth AO.
        float depthFade = clamp(1.0 + worldPos.z * 0.052, 0.48, 1.0);
        albedo *= depthFade;
    } else if (matId < 2.5) {
        // Monumental 3D underside stone extrusion: rich dark charcoal-slate depth gradient + subtle alpine sky bounce.
        float depthFade = clamp(1.0 + worldPos.z * 0.080, 0.34, 1.0);
        albedo *= depthFade;
        albedo += vec3(0.02, 0.035, 0.05) * (1.0 - depthFade);
    } else if (matId < 4.5) {
        // Floating 3D carved ivory-stone JAVA EDITION letters.
        float subGrad = clamp((worldPos.y + 4.8) / 2.6, 0.0, 1.0);
        albedo *= mix(0.92, 1.08, subGrad);
    } else {
        // Material 5: True 45-degree beveled stone rim catching crisp golden-hour sunlit highlights
        // on upper/left bevels and sculptural shading on lower/right bevels!
        float bevelBright = clamp(dot(N, normalize(vec3(-0.35, 0.85, 0.40))) * 0.5 + 0.5, 0.0, 1.0);
        albedo *= mix(0.68, 1.22, bevelBright);
    }

    // Sculptural golden-hour architectural stone lighting: warm directional key + cool alpine sky fill.
    float ndl = max(dot(N, L), 0.0);
    float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 skyFill = mix(vec3(0.36, 0.40, 0.46), vec3(0.74, 0.74, 0.72), hemi);
    vec3 lit = albedo * (skyFill * 0.62 + KeyColor.rgb * ndl * 0.66);

    // Crisp rim specular strictly on the 45-degree beveled edges (sculptural craftsmanship, zero plastic sheen!).
    if (matId > 4.5) {
        float spec = pow(max(dot(N, H), 0.0), 28.0);
        lit += KeyColor.rgb * spec * 0.36;
    }

    // Subtle sunlit diagonal shimmer sweeping gently across the stone every ~7 seconds.
    float diagCoord = worldPos.x * 0.034 - worldPos.y * 0.022;
    float sweepBand = exp(-pow((diagCoord - SweepParams.x) * 4.5, 2.0)) * SweepParams.z;
    lit += vec3(1.0, 0.96, 0.88) * sweepBand * smoothstep(0.3, 0.95, N.z) * 0.14;

    fragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
}
