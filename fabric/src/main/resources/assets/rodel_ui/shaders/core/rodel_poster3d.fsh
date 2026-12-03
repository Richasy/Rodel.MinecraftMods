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

// Subtle noble cut-limestone block variation (100% integer-indexed, clean architectural stone, zero stains!).
float slabTone(ivec2 blockId) {
    float v = ihash21(blockId);
    if (v < 0.25) return -0.032;
    if (v < 0.50) return -0.010;
    if (v < 0.75) return 0.012;
    return 0.034;
}

float fineGrain(ivec2 cell) {
    float v = ihash21(cell + ivec2(137, 293));
    return (v - 0.5) * 0.028;
}

// Sparse, stately monolithic cut-limestone joints ("横平竖直", keeping the upper crown pure & unbroken!).
// Returns vec3(darkGroove, sunlitLip, blockToneOffset).
vec3 cleanAshlarMasonry(ivec2 cell, float worldY, int seed) {
    int courseH = 14;
    int slabW = 24;
    int rowIdx = int(floor(float(cell.y) / float(courseH)));
    int localY = imod(cell.y, courseH);

    int stagger = imod(rowIdx + seed, 2) * (slabW / 2);
    int shiftedX = cell.x + stagger;
    int colIdx = int(floor(float(shiftedX) / float(slabW)));
    int localX = imod(shiftedX, slabW);

    float tone = slabTone(ivec2(colIdx + seed * 13, rowIdx * 7 + 3));

    // Keep the top crown & very bottom rim clean and unbroken; sparsely chisel mid/lower stone courses only!
    bool inSafeBand = (worldY > -0.35 && worldY < 3.65);
    bool vJoint = inSafeBand && (ihash21(ivec2(colIdx * 5 + seed, rowIdx * 11 + 17)) > 0.62);
    bool hJoint = inSafeBand && (ihash21(ivec2(colIdx * 3 + 7, rowIdx * 13 + seed)) > 0.52);

    float hDark = (hJoint && localY == 0) ? 1.0 : 0.0;
    float hLip  = (hJoint && localY == 1) ? 1.0 : 0.0;
    float vDark = (vJoint && localX == 0) ? 1.0 : 0.0;
    float vLip  = (vJoint && localX == 1) ? 1.0 : 0.0;

    float dark = clamp(hDark + vDark, 0.0, 1.0);
    float lip = clamp((hLip + vLip) * (1.0 - dark), 0.0, 1.0);
    return vec3(dark, lip, tone);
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
    float texel = 0.22;

    if (matId < 0.5) {
        // Refined, stately monolithic carved limestone front face (clean top crown, sparse architectural joints!).
        ivec2 cell = ivec2(floor(worldPos.xy / texel));
        float vertBand = clamp((worldPos.y + 1.4) / 7.0, 0.0, 1.0);
        albedo *= mix(0.90, 1.10, vertBand);

        vec3 masonry = cleanAshlarMasonry(cell, worldPos.y, seed);
        albedo += vec3(masonry.z + fineGrain(cell) * 0.75);
        albedo = mix(albedo, albedo * 0.68, masonry.x * 0.72);
        albedo = mix(albedo, min(vec3(1.0), albedo * 1.14), masonry.y * 0.58);
    } else if (matId < 1.5) {
        // Clean cut-stone side walls with sparse mid-height architectural seam (unbroken upper crown!).
        ivec2 wallCell = ivec2(floor(vec2(worldPos.z, worldPos.y) / texel));
        int wy = imod(wallCell.y, 14);
        int wRow = int(floor(float(wallCell.y) / 14.0));
        int wCol = int(floor(float(wallCell.x + imod(wRow, 2) * 10) / 20.0));
        albedo += vec3(slabTone(ivec2(wCol, wRow + 19)) * 0.7 + fineGrain(wallCell) * 0.6);
        if (wy == 0 && worldPos.y > -0.35 && worldPos.y < 3.65) {
            albedo *= 0.76;
        }
        float depthAO = clamp(1.0 + worldPos.z * 0.068, 0.42, 1.0);
        albedo *= depthAO;
    } else if (matId < 2.5) {
        // Clean dark-basalt 3D underside extrusion with subtle wide architectural blocks & overhang AO!
        ivec2 botCell = ivec2(floor(vec2(worldPos.x, worldPos.z) / texel));
        int bx = imod(botCell.x, 22);
        int bCol = int(floor(float(botCell.x) / 22.0));
        int bRow = int(floor(float(botCell.y) / 16.0));
        albedo += vec3(slabTone(ivec2(bCol + 31, bRow)) * 0.5 + fineGrain(botCell) * 0.45);
        if (bx == 0) {
            albedo *= 0.80;
        }
        float overhangCrease = mix(0.64, 1.0, smoothstep(0.0, -1.6, worldPos.z));
        float depthFade = clamp(1.0 + worldPos.z * 0.072, 0.36, 1.0);
        albedo *= overhangCrease * depthFade;
    } else if (matId < 4.5) {
        // Metallic burnished-gold JAVA EDITION front face with classic Minecraft Story-Mode golden horizon gradient!
        // subBaseY = -4.30, height = 7 * 0.34 = 2.38 -> y in [-4.30 .. -1.92].
        float t = clamp((worldPos.y + 4.30) / 2.38, 0.0, 1.0);
        vec3 deepAmber = vec3(0.68, 0.42, 0.11);
        vec3 warmGold  = vec3(0.95, 0.72, 0.25);
        vec3 champGold = vec3(1.00, 0.93, 0.62);
        vec3 ivorySheen = vec3(1.00, 0.99, 0.88);
        vec3 gold;
        if (t < 0.48) {
            gold = mix(deepAmber, warmGold, t / 0.48);
        } else if (t < 0.82) {
            gold = mix(warmGold, champGold, (t - 0.48) / 0.34);
        } else {
            gold = mix(champGold, ivorySheen, (t - 0.82) / 0.18);
        }
        // Subtle metallic specular sheen sweep across gold letters.
        float diagCoord = worldPos.x * 0.045 - worldPos.y * 0.03;
        float sweepBand = exp(-pow((diagCoord - SweepParams.x) * 4.2, 2.0)) * SweepParams.z;
        gold += vec3(0.32, 0.28, 0.18) * sweepBand;
        fragColor = vec4(clamp(gold, 0.0, 1.0), 1.0);
        return;
    } else if (matId < 5.5) {
        // Material 5: Stone 45-degree sculpted bevels catching sunlit limestone rim & carved dark shadow.
        float bevelLight = dot(N, normalize(vec3(-0.32, 0.88, 0.35)));
        if (bevelLight > 0.15) {
            albedo = mix(albedo, vec3(0.98, 0.97, 0.94), smoothstep(0.15, 0.90, bevelLight) * 0.74);
        } else {
            albedo = mix(albedo, vec3(0.10, 0.10, 0.12), smoothstep(0.15, -0.75, bevelLight) * 0.86);
        }
    } else if (matId < 6.5) {
        // Material 6: Burnished bronze JAVA EDITION left/right 3D extruded walls.
        float depthFade = clamp(1.0 + (worldPos.z - 0.9) * 0.22, 0.32, 1.0);
        vec3 bronzeSide = mix(vec3(0.32, 0.20, 0.06), vec3(0.74, 0.50, 0.16), clamp(N.y * 0.5 + 0.5, 0.0, 1.0));
        fragColor = vec4(clamp(bronzeSide * depthFade, 0.0, 1.0), 1.0);
        return;
    } else if (matId < 7.5) {
        // Material 7: Deep antique espresso-bronze JAVA EDITION 3D underside extrusion.
        float depthFade = clamp(1.0 + (worldPos.z - 0.9) * 0.26, 0.24, 1.0);
        vec3 bronzeBot = vec3(0.28, 0.17, 0.05) * depthFade;
        fragColor = vec4(clamp(bronzeBot, 0.0, 1.0), 1.0);
        return;
    } else {
        // Material 8: Metallic gold 45-degree bevel rim on JAVA EDITION (bright cream-gold top, deep bronze lower edge).
        float bevelLight = dot(N, normalize(vec3(-0.30, 0.90, 0.35)));
        vec3 bCol = bevelLight > 0.15
            ? mix(vec3(0.98, 0.84, 0.42), vec3(1.00, 0.99, 0.88), smoothstep(0.15, 0.90, bevelLight))
            : mix(vec3(0.56, 0.34, 0.09), vec3(0.14, 0.08, 0.02), smoothstep(0.15, -0.75, bevelLight));
        fragColor = vec4(clamp(bCol, 0.0, 1.0), 1.0);
        return;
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
