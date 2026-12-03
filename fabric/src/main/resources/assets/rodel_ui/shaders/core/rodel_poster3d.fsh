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

// Exact integer modulo & deterministic integer PCG hash (zero float-reciprocal mod() cliff, zero TV-snow flicker!).
int imod(int a, int m) {
    int r = a % m;
    return r < 0 ? r + m : r;
}

float ihash21(ivec2 p) {
    uint x = uint(p.x) * 374761393u + uint(p.y) * 668265263u + 1442695041u;
    x = (x ^ (x >> 13u)) * 1274126177u;
    x = x ^ (x >> 16u);
    return float(x & 0x00FFFFFFu) * (1.0 / 16777216.0);
}

// Noble 4-level carved Minecraft limestone block variation (100% integer-indexed, rock-solid static).
float stoneStep(ivec2 cell) {
    float n1 = ihash21(cell);
    float n2 = ihash21(ivec2(cell.x >> 1, cell.y >> 1) + ivec2(19, 31));
    float v = n1 * 0.35 + n2 * 0.65;
    if (v < 0.22) return -0.055;
    if (v < 0.48) return -0.018;
    if (v < 0.78) return 0.022;
    return 0.055;
}

// Bold chiseled Minecraft stone-brick cracks using 100% exact integer math (zero floating-point noise!).
vec2 boldStoneCracks(ivec2 cell, int seed) {
    int courseH = 5;
    int rowIdx = int(floor(float(cell.y) / float(courseH)));
    int segX = int(floor(float(cell.x) / 3.0));
    int jitterY = ihash21(ivec2(segX, rowIdx + seed * 7)) > 0.62 ? 1 : 0;
    int localY = imod(cell.y + jitterY, courseH);

    int slabW = 8 + int(ihash21(ivec2(rowIdx, 71)) * 4.0);
    int offsetX = int(ihash21(ivec2(rowIdx, 37)) * float(slabW));
    int shiftedX = cell.x + offsetX;
    int colIdx = int(floor(float(shiftedX) / float(slabW)));
    int segY = int(floor(float(cell.y) / 3.0));
    int jitterX = ihash21(ivec2(colIdx, segY + 13)) > 0.65 ? 1 : 0;
    int localX = imod(shiftedX + jitterX, slabW);

    bool hOn = ihash21(ivec2(colIdx * 3 + seed, rowIdx * 5 + 11)) > 0.46;
    bool vOn = ihash21(ivec2(colIdx * 7 + 19, rowIdx * 3 + seed)) > 0.48;

    float hDark = (hOn && localY == 0) ? 1.0 : 0.0;
    float hLip  = (hOn && localY == 1) ? 1.0 : 0.0;
    float vDark = (vOn && localX == 0) ? 1.0 : 0.0;
    float vLip  = (vOn && localX == 1) ? 1.0 : 0.0;

    // Sparse bold weathered fracture chips along stone blocks.
    int diagSum = cell.x + cell.y + seed * 3;
    int diagBand = imod(diagSum, 26);
    int diagCellA = int(floor(float(diagSum) / 26.0));
    int diagCellB = int(floor(float(cell.x - cell.y) / 6.0));
    bool diagOn = ihash21(ivec2(diagCellA, diagCellB + 97)) > 0.78;
    float dDark = (diagOn && diagBand == 0) ? 1.0 : 0.0;
    float dLip  = (diagOn && diagBand == 1) ? 1.0 : 0.0;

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
    int seed = int(floor(matInfo.y + 0.5));
    if (matId > 2.5 && matId < 3.5) {
        // Deep recessed Creeper face cutout inside 'A'.
        fragColor = vec4(vec3(0.045, 0.048, 0.055), 1.0);
        return;
    }

    vec3 albedo = baseColor.rgb;
    float texel = 0.40;

    if (matId < 0.5) {
        // Authentic chunky Minecraft pixel-block cracked stone front face (100% integer-indexed, zero flicker!).
        ivec2 cell = ivec2(floor(worldPos.xy / texel));
        float vertBand = clamp((float(cell.y) + 3.0) / 17.0, 0.0, 1.0);
        albedo *= mix(0.88, 1.12, vertBand);
        albedo += vec3(stoneStep(cell));

        vec2 cracks = boldStoneCracks(cell, seed);
        albedo = mix(albedo, vec3(0.24, 0.23, 0.23), cracks.x * 0.78);
        albedo = mix(albedo, min(vec3(1.0), albedo * 1.24), cracks.y * 0.72);
    } else if (matId < 1.5) {
        // Sculpted pixel-textured left/right 3D stone walls with stepped strata & depth AO!
        ivec2 wallCell = ivec2(floor(vec2(worldPos.z, worldPos.y) / texel));
        albedo += vec3(stoneStep(wallCell) * 0.85);
        int wyOff = ihash21(ivec2(wallCell.x >> 1, 41)) > 0.5 ? 1 : 0;
        bool strataOn = imod(wallCell.y + wyOff, 6) == 0
            && ihash21(ivec2(int(floor(float(wallCell.x) / 3.0)), int(floor(float(wallCell.y) / 6.0)) + 7)) > 0.45;
        if (strataOn) {
            albedo *= 0.52;
        }
        float depthAO = clamp(1.0 + worldPos.z * 0.068, 0.40, 1.0);
        albedo *= depthAO;
    } else if (matId < 2.5) {
        // Monumental dark-basalt 3D underside extrusion with authentic blocky stone texture & physical contact AO!
        ivec2 botCell = ivec2(floor(vec2(worldPos.x, worldPos.z) / texel));
        albedo += vec3(stoneStep(botCell) * 0.55);
        bool ribOn = imod(botCell.x, 7) == 0
            && ihash21(ivec2(int(floor(float(botCell.x) / 7.0)), int(floor(float(botCell.y) / 4.0)) + 23)) > 0.44;
        if (ribOn) {
            albedo *= 0.56;
        }
        float overhangCrease = mix(0.62, 1.0, smoothstep(0.0, -1.6, worldPos.z));
        float depthFade = clamp(1.0 + worldPos.z * 0.075, 0.34, 1.0);
        albedo *= overhangCrease * depthFade;
    } else if (matId < 4.5) {
        // Floating 3D carved stone JAVA EDITION letters with matching chunky stone grain!
        ivec2 subCell = ivec2(floor(worldPos.xy / (texel * 0.68)));
        float subGrad = clamp((worldPos.y + 4.8) / 2.6, 0.0, 1.0);
        albedo *= mix(0.86, 1.12, subGrad);
        albedo += vec3(stoneStep(subCell) * 0.60);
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
