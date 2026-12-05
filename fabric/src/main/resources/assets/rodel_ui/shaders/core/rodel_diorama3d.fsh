#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DioramaUniforms {
    mat4 MvpMat;
    vec4 LightDir;      // xyz normalized warm sunlight direction, w = ambient boost
    vec4 KeyColor;      // rgb warm sun key color, w = lightTheme flag (1=light, 0=dark)
    vec4 RimColor;      // rgb alpine sky fill / rim color, w = highContrast flag
    vec4 ExtraParams;   // x = sweepPos (-2..2), y = time, z = sweepIntensity, w = dimensionKind (0=overworld, 1=nether, 2=end)
};

layout(location = 0) in vec3 worldPos;
layout(location = 1) in vec3 worldNormal;
layout(location = 2) in vec4 baseColor;
layout(location = 3) in vec2 matInfo;   // x = materialClass (0..10), y = sunVisibility (0..1)
layout(location = 4) in vec2 extraInfo; // x = localGlow (0..1), y = brickPart (0=block, 1=stud, 2=baseTrim)

layout(location = 0) out vec4 fragColor;

// Computes real normal-perturbed LEGO molded brick bevel and crisp seam darkening along each brick boundary.
void legoBrickBevel(vec3 p, vec3 n, out vec3 bevelN, out float seamDark, out float edgeHighlight) {
    // Shift by +5.5 on X/Z so brick coordinates align cleanly with integer voxels!
    vec3 shifted = vec3(p.x + 5.5, p.y, p.z + 5.5);
    vec3 f = fract(shifted + 0.0005);
    vec3 an = abs(n);

    float u, v;
    vec3 tU, tV;
    if (an.y > 0.5) {
        u = f.x; v = f.z;
        tU = vec3(1.0, 0.0, 0.0);
        tV = vec3(0.0, 0.0, 1.0);
    } else if (an.x > 0.5) {
        u = f.z; v = f.y;
        tU = vec3(0.0, 0.0, 1.0);
        tV = vec3(0.0, 1.0, 0.0);
    } else {
        u = f.x; v = f.y;
        tU = vec3(1.0, 0.0, 0.0);
        tV = vec3(0.0, 1.0, 0.0);
    }

    float bevelW = 0.095;
    float bu = 0.0;
    if (u < bevelW) bu = -(1.0 - u / bevelW);
    else if (u > 1.0 - bevelW) bu = (u - (1.0 - bevelW)) / bevelW;

    float bv = 0.0;
    if (v < bevelW) bv = -(1.0 - v / bevelW);
    else if (v > 1.0 - bevelW) bv = (v - (1.0 - bevelW)) / bevelW;

    float minDist = min(min(u, 1.0 - u), min(v, 1.0 - v));
    seamDark = smoothstep(0.032, 0.0, minDist);
    edgeHighlight = smoothstep(bevelW, 0.025, minDist) * (1.0 - seamDark * 0.7);
    bevelN = normalize(n + (tU * bu + tV * bv) * 0.42);
}

void main() {
    float matId = matInfo.x;
    float sunVis = clamp(matInfo.y, 0.0, 1.0);
    float localGlow = clamp(extraInfo.x, 0.0, 1.0);
    float brickPart = extraInfo.y;

    vec3 geomN = normalize(worldNormal);
    vec3 L = normalize(LightDir.xyz);
    // Camera viewing direction from (+X, +Y, +Z) isometric turntable vantage.
    vec3 V = normalize(vec3(0.58, 0.48, 0.66));
    vec3 H = normalize(L + V);

    // High-Contrast accessibility mode: crisp flat graphic readability.
    if (RimColor.w > 0.5) {
        if (matId > 3.5 && matId < 4.5) {
            fragColor = vec4(vec3(0.35, 0.78, 1.0) * 0.80, 0.80);
            return;
        }
        if (matId > 9.5) {
            fragColor = vec4(vec3(0.88, 0.94, 1.0) * 0.50, 0.50);
            return;
        }
        float ndlHc = 0.60 + 0.40 * max(dot(geomN, L), 0.0);
        vec3 hcCol = matId > 6.5 && matId < 7.5
            ? vec3(0.20)
            : (matId > 7.5 && matId < 8.5 ? vec3(1.0, 0.96, 0.25) : clamp(baseColor.rgb * ndlHc, 0.0, 1.0));
        fragColor = vec4(hcCol, 1.0);
        return;
    }

    bool isWater = (matId > 3.5 && matId < 4.5);
    bool isEmissive = (matId > 4.5 && matId < 5.5);
    bool isMetal = (matId > 5.5 && matId < 6.5);
    bool isPlinth = (matId > 6.5 && matId < 7.5);
    bool isPlayer = (matId > 7.5 && matId < 8.5);
    bool isGlass = (matId > 9.5);
    bool isStud = (brickPart > 0.5 && brickPart < 1.5);
    bool isBaseTrim = (brickPart > 1.5);

    // Translucent glossy LEGO trans-blue water tiles & clear glass bricks (premultiplied alpha pass).
    if (isWater || isGlass) {
        float alpha = baseColor.a;
        vec3 albedo = baseColor.rgb;
        vec3 bevelN;
        float seamDark, edgeHi;
        legoBrickBevel(worldPos, geomN, bevelN, seamDark, edgeHi);
        float ndl = max(dot(bevelN, L), 0.0);
        float fresnel = pow(1.0 - max(dot(bevelN, V), 0.0), 2.8);
        float spec = pow(max(dot(bevelN, H), 0.0), isWater ? 54.0 : 68.0);
        vec3 col = albedo * (0.62 + 0.52 * ndl * mix(0.45, 1.0, sunVis))
            + RimColor.rgb * fresnel * (isWater ? 0.42 : 0.50)
            + vec3(1.0, 0.98, 0.94) * spec * (isWater ? 0.72 : 0.80)
            + vec3(0.80, 0.95, 1.0) * edgeHi * 0.14;
        col = clamp(col, 0.0, 1.0);
        fragColor = vec4(col * alpha, alpha);
        return;
    }

    // Radiant glowing LEGO trans-orange lanterns, torches, glowstone, lava.
    if (isEmissive) {
        float pulse = 0.96 + 0.04 * sin(ExtraParams.y * 3.1 + worldPos.x * 1.7 + worldPos.z * 2.1);
        float ndl = max(dot(geomN, L), 0.0);
        float spec = pow(max(dot(geomN, H), 0.0), 32.0);
        vec3 glow = baseColor.rgb * (1.10 + 0.16 * ndl) * pulse + vec3(0.22, 0.16, 0.06) + vec3(1.0, 0.95, 0.80) * spec * 0.35;
        fragColor = vec4(clamp(glow, 0.0, 1.0), 1.0);
        return;
    }

    // Pristine injection-molded glossy LEGO ABS plastic surface!
    vec3 albedo = baseColor.rgb;
    float ao = clamp(baseColor.a, 0.32, 1.0);
    vec3 N = geomN;
    float seamDark = 0.0;
    float edgeHi = 0.0;

    if (!isPlayer && !isStud && !isBaseTrim) {
        legoBrickBevel(worldPos, geomN, N, seamDark, edgeHi);
        // Crisp subtle seam crease between adjacent LEGO bricks.
        albedo *= mix(1.0, 0.80, seamDark * 0.65);
    }

    if (isPlinth) {
        // Sleek LEGO Architecture matte-black/charcoal display base with subtle sculpted sheen!
        float baseGrad = smoothstep(-1.15, 0.35, worldPos.y);
        albedo *= mix(0.78, 1.18, baseGrad);
    }

    // Strong studio product-photography lighting:
    // Warm directional key sun + real cast shadow (sunVis) + clean cool-sky bounce + glossy ABS specular!
    float ndl = max(dot(N, L), 0.0);
    float geomNdl = max(dot(geomN, L), 0.0);
    float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);

    vec3 shadowBounce = vec3(0.28, 0.34, 0.44);
    vec3 skyFillTop = RimColor.rgb * 1.06;
    if (ExtraParams.w > 0.5 && ExtraParams.w < 1.5) {
        shadowBounce = vec3(0.48, 0.24, 0.18);
        skyFillTop = vec3(0.92, 0.68, 0.54);
    } else if (ExtraParams.w > 1.5) {
        shadowBounce = vec3(0.32, 0.28, 0.46);
        skyFillTop = vec3(0.86, 0.80, 1.00);
    }

    // Crisp shadow vs sun contrast: cast shadows keep rich sky fill while sunlit faces glow warmly!
    float effectiveSun = mix(0.22, 1.0, sunVis);
    vec3 ambientFill = mix(shadowBounce, skyFillTop, hemi) * (0.48 + LightDir.w * 0.18);
    // Classic isometric LEGO wall contrast: sunlit +Z face pops bright, shaded +X face steps back cleanly.
    float isoFace = abs(geomN.x) > 0.5 ? 0.84 : (abs(geomN.z) > 0.5 ? 1.06 : 1.04);
    vec3 directSun = KeyColor.rgb * ndl * effectiveSun * 0.92 * mix(0.68, 1.0, ao);
    vec3 lit = albedo * isoFace * (ambientFill * ao + directSun);

    // Glossy LEGO ABS plastic specular highlight on brick tops, studs, beveled edges, and metallic plaque!
    float specPower = isMetal ? 26.0 : (isPlinth ? 44.0 : (isStud ? 36.0 : 38.0));
    float specStrength = isMetal ? 0.74 : (isPlinth ? 0.36 : (isStud ? 0.40 : (isPlayer ? 0.38 : 0.38)));
    float spec = pow(max(dot(N, H), 0.0), specPower) * effectiveSun;
    vec3 specCol = isMetal ? mix(vec3(1.0, 0.94, 0.72), vec3(1.0), 0.5) : vec3(1.0, 0.98, 0.93);
    lit += specCol * spec * specStrength;

    // Crisp bright edge catchlight on sunlit LEGO brick bevels and stud tops!
    float sunlitBevel = edgeHi * smoothstep(0.05, 0.75, geomNdl) * effectiveSun;
    lit += KeyColor.rgb * sunlitBevel * (isPlinth ? 0.20 : 0.20);

    // Studio Fresnel rim light so every silhouette feels luminous & collectible.
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.8);
    lit += mix(RimColor.rgb, vec3(1.0), 0.25) * fresnel * (isPlinth ? 0.22 : 0.24) * ao;

    // Warm local lantern/torch/lava bounce light baked per vertex.
    if (localGlow > 0.005) {
        lit += vec3(1.0, 0.74, 0.34) * localGlow * 0.52;
    }

    // Sunlit glossy studio sweep gliding across the live Hero LEGO figurine every ~7s (echoes Title Screen!).
    if (ExtraParams.z > 0.005) {
        float diagCoord = (worldPos.x - worldPos.z) * 0.095 + worldPos.y * 0.055;
        float sweepBand = exp(-pow((diagCoord - ExtraParams.x) * 3.6, 2.0)) * ExtraParams.z;
        lit += vec3(1.0, 0.97, 0.88) * sweepBand * smoothstep(0.0, 0.85, max(geomNdl, geomN.y)) * 0.22;
    }

    fragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
}
