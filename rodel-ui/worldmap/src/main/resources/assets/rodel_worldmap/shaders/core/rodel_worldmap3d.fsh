#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform WorldMapFrameUniforms {
    mat4 MvpMat;
    vec4 LightDir;      // xyz = normalized sun key dir, w = ambient boost
    vec4 KeyColor;      // rgb = warm sun key, w = lightTheme (1=light, 0=dark)
    vec4 RimColor;      // rgb = alpine sky fill / rim, w = highContrast
    vec4 CameraPos;     // xyz = camera pos relative to focus, w = dimensionKind (0=overworld, 1=nether, 2=end)
    vec4 ExtraParams;   // x = clipRadius (blocks), y = clipMode (0=mist, 1=medallion), z = timeSeconds, w = renderFlags (bit0=cutaway, bit1=drainWater)
    vec4 FogColor;      // rgb = atmospheric horizon mist color, w = fogStrength
};

layout(location = 0) in vec3 localBrickPos;
layout(location = 1) in vec3 relWorldPos;
layout(location = 2) in vec3 worldNormal;
layout(location = 3) in vec4 baseColor;
layout(location = 4) in vec2 matInfo;
layout(location = 5) in vec3 extraInfo; // x = localGlow, y = brickPart, z = lodStep

layout(location = 0) out vec4 fragColor;

void legoBrickBevel(vec3 p, vec3 n, float lodStep, float strengthScale, out vec3 bevelN, out float seamDark, out float edgeHighlight) {
    if (strengthScale <= 0.005) {
        bevelN = n;
        seamDark = 0.0;
        edgeHighlight = 0.0;
        return;
    }
    vec3 brickCoord = p / max(1.0, lodStep);
    vec3 dfx = dFdx(brickCoord);
    vec3 dfy = dFdy(brickCoord);
    float footprint = max(length(dfx), length(dfy));
    float lodFade = lodStep > 1.5 ? 0.16 : 1.0;
    float detailFade = (1.0 - smoothstep(0.10, 0.38, footprint)) * strengthScale * lodFade;
    if (detailFade <= 0.001) {
        bevelN = n;
        seamDark = 0.0;
        edgeHighlight = 0.0;
        return;
    }

    vec3 f = fract(brickCoord + 0.0005);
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

    float bevelW = 0.092;
    float bu = 0.0;
    if (u < bevelW) bu = -(1.0 - u / bevelW);
    else if (u > 1.0 - bevelW) bu = (u - (1.0 - bevelW)) / bevelW;

    float bv = 0.0;
    if (v < bevelW) bv = -(1.0 - v / bevelW);
    else if (v > 1.0 - bevelW) bv = (v - (1.0 - bevelW)) / bevelW;

    float minDist = min(min(u, 1.0 - u), min(v, 1.0 - v));
    seamDark = smoothstep(0.032, 0.0, minDist) * detailFade;
    edgeHighlight = smoothstep(bevelW, 0.025, minDist) * (1.0 - seamDark * 0.7) * detailFade;
    bevelN = normalize(n + (tU * bu + tV * bv) * (0.34 * detailFade));
}

void main() {
    float matId = matInfo.x;
    float sunVis = clamp(matInfo.y, 0.0, 1.0);
    float localGlow = clamp(extraInfo.x, 0.0, 1.0);
    float brickPart = extraInfo.y;
    float lodStep = extraInfo.z;

    bool isPlinth = (matId > 6.5 && matId < 7.5);
    bool isPlayer = (matId > 7.5 && matId < 8.5);
    bool isCutawayCap = (matId > 10.5 && matId < 11.5);
    bool isWaypoint = (matId > 11.5);
    bool isWater = (matId > 3.5 && matId < 4.5);
    bool isCutaway = (mod(ExtraParams.w, 2.0) > 0.5);
    bool isDrainedSeabed = (ExtraParams.w > 1.5);

    // Instant zero-remesh drained seabed & drained aquifer view: discard water while preserving glass roofs/domes.
    if (isWater && isDrainedSeabed) {
        discard;
    }

    // Sculpted tabletop medallion clipping in HUD minimap diorama mode (clipMode > 0.5).
    float radialDist = length(relWorldPos.xz);
    float clipRadius = ExtraParams.x;
    bool isMedallion = ExtraParams.y > 0.5;
    if (isMedallion && clipRadius > 0.5 && !isPlinth && !isPlayer && !isWaypoint) {
        if (radialDist > clipRadius || relWorldPos.y < -5.35) {
            discard;
        }
    }

    vec3 geomN = normalize(worldNormal);
    vec3 L = normalize(LightDir.xyz);
    vec3 viewVec = CameraPos.xyz - relWorldPos;
    vec3 V = length(viewVec) > 0.001 ? normalize(viewVec) : normalize(vec3(0.58, 0.48, 0.66));
    vec3 H = normalize(L + V);
    vec3 camDir = length(CameraPos.xyz) > 0.001 ? normalize(CameraPos.xyz) : vec3(0.0, 0.6, 0.8);
    // Smoothly eliminate brick seams & bevel grid lines as camera pitches into Top-Down plan view.
    float topDownBlend = smoothstep(0.74, 0.90, camDir.y);
    float bevelScale = 1.0 - topDownBlend;

    // High-Contrast accessibility mode.
    if (RimColor.w > 0.5) {
        if (isWater) {
            fragColor = vec4(vec3(0.35, 0.78, 1.0) * 0.80, 0.80);
            return;
        }
        if (matId > 9.5 && matId < 10.5) {
            fragColor = vec4(vec3(0.88, 0.94, 1.0) * 0.50, 0.50);
            return;
        }
        float ndlHc = 0.62 + 0.38 * max(dot(geomN, L), 0.0);
        vec3 hcCol = isPlinth ? vec3(0.18)
            : (isPlayer ? vec3(1.0, 0.96, 0.25)
            : (isWaypoint ? baseColor.rgb : clamp(baseColor.rgb * ndlHc, 0.0, 1.0)));
        fragColor = vec4(hcCol, 1.0);
        return;
    }

    bool isEmissive = (matId > 4.5 && matId < 5.5);
    bool isMetal = (matId > 5.5 && matId < 6.5);
    bool isGlass = (matId > 9.5 && matId < 10.5);
    bool isSmooth = (brickPart > 0.5 && brickPart < 1.5);
    bool isBaseTrim = (brickPart > 1.5 && brickPart < 2.5);
    bool isSubmerged = (brickPart > 2.5);

    // Subtle horizon atmospheric mist in fullscreen world-map mode.
    float fogFactor = 0.0;
    if (!isMedallion && clipRadius > 1.0 && FogColor.w > 0.001) {
        fogFactor = smoothstep(clipRadius * 0.70, clipRadius * 1.05, radialDist) * FogColor.w;
    }

    // Smooth translucent water & clear glass bricks (premultiplied alpha pass).
    if (isWater || isGlass) {
        float alpha = baseColor.a;
        vec3 albedo = baseColor.rgb;
        vec3 bevelN = geomN;
        float seamDark = 0.0;
        float edgeHi = 0.0;
        if (isGlass) {
            legoBrickBevel(localBrickPos, geomN, lodStep, bevelScale, bevelN, seamDark, edgeHi);
        }
        float ndl = max(dot(bevelN, L), 0.0);
        float fresnel = pow(1.0 - max(dot(bevelN, V), 0.0), 2.8);
        float spec = pow(max(dot(bevelN, H), 0.0), isWater ? 56.0 : 66.0);
        vec3 col = albedo * (0.48 + 0.43 * ndl * mix(0.48, 1.0, sunVis))
            + RimColor.rgb * fresnel * (isWater ? 0.24 : 0.34)
            + vec3(1.0, 0.98, 0.94) * spec * (isWater ? 0.29 : 0.45)
            + vec3(0.80, 0.95, 1.0) * edgeHi * (isGlass ? 0.12 : 0.0);
        if (isMedallion) {
            col *= 1.04;
        }
        col = col / (vec3(1.0) + max(col - vec3(0.78), vec3(0.0)) * 0.64);
        col = mix(clamp(col, 0.0, 1.0), FogColor.rgb, fogFactor);
        float outAlpha = alpha * (1.0 - fogFactor * 0.65);
        fragColor = vec4(col * outAlpha, outAlpha);
        return;
    }

    // Waypoint beacon spires: crisp architectural marker with gentle breathing luminance.
    if (isWaypoint) {
        float pulse = 0.90 + 0.10 * sin(ExtraParams.z * 3.4 + relWorldPos.y * 0.4);
        float ndl = max(dot(geomN, L), 0.0);
        float fresnel = pow(1.0 - max(dot(geomN, V), 0.0), 2.2);
        vec3 col = baseColor.rgb * (0.86 + 0.30 * ndl) * pulse + vec3(1.0) * fresnel * 0.28;
        fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
        return;
    }

    // Radiant emissive torches, lanterns, glowstone, lava.
    if (isEmissive) {
        float pulse = 0.96 + 0.04 * sin(ExtraParams.z * 3.1 + localBrickPos.x * 1.7 + localBrickPos.z * 2.1);
        float ndl = max(dot(geomN, L), 0.0);
        float spec = pow(max(dot(geomN, H), 0.0), 32.0);
        vec3 glow = baseColor.rgb * (1.10 + 0.16 * ndl) * pulse
            + vec3(0.22, 0.16, 0.06)
            + vec3(1.0, 0.95, 0.80) * spec * 0.35;
        glow = mix(clamp(glow, 0.0, 1.0), FogColor.rgb, fogFactor * 0.75);
        fragColor = vec4(glow, 1.0);
        return;
    }

    // Glossy LEGO ABS plastic miniature terrain & architectural section model.
    vec3 albedo = baseColor.rgb;
    float ao = clamp(baseColor.a, 0.34, 1.0);
    vec3 N = geomN;
    float seamDark = 0.0;
    float edgeHi = 0.0;

    if (!isPlayer && !isSmooth && !isBaseTrim && !isCutawayCap) {
        legoBrickBevel(localBrickPos, geomN, lodStep, bevelScale, N, seamDark, edgeHi);
        albedo *= mix(1.0, 0.86, seamDark * 0.55);
        // Slightly soften hyper-saturated biome hues on fullscreen surface terrain while keeping colors crisp.
        if (!isMedallion) {
            float luma = dot(albedo, vec3(0.2126, 0.7152, 0.0722));
            albedo = mix(vec3(luma), albedo, 0.98);
        }
    }

    if (isPlinth) {
        float baseGrad = smoothstep(-5.0, 2.0, relWorldPos.y);
        albedo *= mix(0.78, 1.15, baseGrad);
    }

    if (isCutawayCap) {
        // Architectural section cut plane: dark matte slate with subtle coordinate grid cue.
        vec2 gridF = abs(fract(localBrickPos.xz * 0.25) - 0.5);
        float gridLine = 1.0 - smoothstep(0.45, 0.50, max(gridF.x, gridF.y));
        albedo = mix(albedo * 0.92, albedo * 1.12, (1.0 - gridLine) * 0.4);
    }

    float ndl = max(dot(N, L), 0.0);
    float geomNdl = max(dot(geomN, L), 0.0);
    float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);

    vec3 shadowBounce = vec3(0.28, 0.34, 0.44);
    vec3 skyFillTop = RimColor.rgb * 1.05;
    if (CameraPos.w > 0.5 && CameraPos.w < 1.5) {
        shadowBounce = vec3(0.48, 0.24, 0.18);
        skyFillTop = vec3(0.92, 0.68, 0.54);
    } else if (CameraPos.w > 1.5) {
        shadowBounce = vec3(0.32, 0.28, 0.46);
        skyFillTop = vec3(0.86, 0.80, 1.00);
    }

    float minSunFloor = ((isCutaway && !isCutawayCap && !isPlinth) || (isDrainedSeabed && isSubmerged)) ? 0.46 : 0.28;
    float effectiveSun = mix(minSunFloor, 1.0, sunVis);
    vec3 ambientFill = mix(shadowBounce, skyFillTop, hemi) * (0.34 + LightDir.w * 0.10);
    float isoFace = abs(geomN.x) > 0.5 ? 0.84 : (abs(geomN.z) > 0.5 ? 0.96 : 1.00);
    vec3 directSun = KeyColor.rgb * ndl * effectiveSun * 0.63 * mix(0.72, 1.0, ao);
    vec3 lit = albedo * isoFace * (ambientFill * ao + directSun);
    if (isMedallion && !isPlinth) {
        lit *= 1.04;
    } else if (isPlayer) {
        lit *= 1.10;
    } else if (isCutaway && !isCutawayCap && !isPlinth) {
        lit *= 1.06;
    }
    if (isDrainedSeabed && isSubmerged) {
        lit *= 1.16;
    }

    // Calibrated satin miniature sheen (avoids harsh specular blowout across 360-degree orbit angles).
    float specPower = isMetal ? 28.0 : (isPlinth ? 44.0 : 42.0);
    float specStrength = isMetal ? 0.44 : (isCutawayCap ? 0.08 : (isPlinth ? 0.18 : 0.11));
    float spec = pow(max(dot(N, H), 0.0), specPower) * effectiveSun;
    vec3 specCol = isMetal ? mix(vec3(1.0, 0.94, 0.72), vec3(1.0), 0.5) : vec3(1.0, 0.98, 0.93);
    lit += specCol * spec * specStrength;

    float sunlitBevel = edgeHi * smoothstep(0.05, 0.75, geomNdl) * effectiveSun;
    lit += KeyColor.rgb * sunlitBevel * 0.08;

    // Subtle rim light around miniature silhouette.
    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.8);
    lit += mix(RimColor.rgb, vec3(1.0), 0.25) * fresnel * (isCutawayCap ? 0.06 : 0.10) * ao;

    // Warm local lantern/torch/lava bounce light.
    if (localGlow > 0.005) {
        lit += vec3(1.0, 0.74, 0.34) * localGlow * 0.52;
    }

    // Subtle medallion edge darkening along the cut skirt rim.
    if (isMedallion && clipRadius > 0.5 && !isPlinth && !isPlayer) {
        float rimBand = smoothstep(clipRadius - 1.1, clipRadius, radialDist);
        lit *= mix(1.0, 0.78, rimBand);
    }

    // Soft highlight compression keeps bright sand, snow, and sunlit meadows natural without clipping.
    lit = lit / (vec3(1.0) + max(lit - vec3(0.78), vec3(0.0)) * 0.64);
    lit = mix(clamp(lit, 0.0, 1.0), FogColor.rgb, fogFactor);
    fragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
}
