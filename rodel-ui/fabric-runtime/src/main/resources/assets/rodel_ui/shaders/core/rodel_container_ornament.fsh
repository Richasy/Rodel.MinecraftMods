#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) flat in vec4 auraPrimary;
layout(location = 1) in vec2 localPos;
layout(location = 2) flat in vec2 halfSize;
layout(location = 3) flat in vec4 auraSecondary;
layout(location = 4) flat in vec4 motifCol;
layout(location = 5) flat in vec4 styleParams; // x = motifId, y = panelRole, z = auraIntensity, w = motifIntensity
layout(location = 6) flat in float lightFlag;

layout(location = 0) out vec4 fragColor;

const float PI = 3.14159265;
const float TAU = 6.28318530;

vec4 blendOver(vec4 dst, vec4 src) {
    float outA = src.a + dst.a * (1.0 - src.a);
    if (outA <= 0.0001) {
        return vec4(0.0);
    }
    vec3 outRgb = (src.rgb * src.a + dst.rgb * dst.a * (1.0 - src.a)) / outA;
    return vec4(outRgb, outA);
}

float stroke(float d, float halfW, float aa) {
    return 1.0 - smoothstep(max(0.0, halfW - aa * 0.5), halfW + aa * 0.85, abs(d));
}

float fillSdf(float d, float aa) {
    return 1.0 - smoothstep(-aa * 0.5, aa * 0.85, d);
}

float sdSegment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float denom = max(dot(ba, ba), 0.0001);
    float h = clamp(dot(pa, ba) / denom, 0.0, 1.0);
    return length(pa - ba * h);
}

float sdBox(vec2 p, vec2 b) {
    vec2 q = abs(p) - b;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0);
}

float sdDiamond(vec2 p, float r) {
    return (abs(p.x) + abs(p.y) - r) * 0.70710678;
}

float sdEquilateralTriangle(vec2 p, float r) {
    const float k = 1.7320508;
    p.x = abs(p.x) - r;
    p.y = p.y + r / k;
    if (p.x + k * p.y > 0.0) {
        p = vec2(p.x - k * p.y, -k * p.x - p.y) * 0.5;
    }
    p.x -= clamp(p.x, -2.0 * r, 0.0);
    return -length(p) * sign(p.y);
}

// Symmetric corner coordinates: c = (distFromVerticalEdge, distFromHorizontalEdge), >= 0 inside.
float cornerLBracket(vec2 c, float inset, float armLen, float halfW, float aa) {
    float hSeg = sdSegment(c, vec2(inset, inset), vec2(inset + armLen, inset));
    float vSeg = sdSegment(c, vec2(inset, inset), vec2(inset, inset + armLen));
    return max(stroke(hSeg, halfW, aa), stroke(vSeg, halfW, aa));
}

// Computes tailored dual-zone ambient luminescence + edge glass refraction glow.
vec4 computeAmbientAura(vec2 uv, vec2 c, float edgeDist, int motif, int role, float auraInt, bool light) {
    float baseScale = light ? 0.145 : 0.255;

    if (role == 2) {
        // Editorial header chip: smooth horizontal chromatic sweep from left accent stripe.
        float leftDist = localPos.x + halfSize.x;
        float sweep = exp(-max(leftDist, 0.0) / max(halfSize.x * 0.85, 48.0));
        float topRim = exp(-max(localPos.y + halfSize.y, 0.0) / 8.0) * 0.28;
        vec3 col = mix(auraPrimary.rgb, auraSecondary.rgb, clamp(leftDist / max(halfSize.x * 1.4, 60.0), 0.0, 1.0));
        float a = clamp((sweep * 0.82 + topRim * 0.35) * auraInt * baseScale, 0.0, 0.32);
        return vec4(col, a);
    }

    if (role == 1) {
        // Supporting module (Backpack / Quickbar / Side Catalog): restrained top harmonic mist + corner sheen.
        float topDist = localPos.y + halfSize.y;
        float topMist = exp(-max(topDist, 0.0) / 34.0);
        float edgeRim = exp(-max(edgeDist, 0.0) / 14.0) * 0.32;
        vec3 col = mix(auraPrimary.rgb, auraSecondary.rgb, uv.x * 0.35 + 0.5);
        float a = clamp((topMist * 0.65 + edgeRim * 0.35) * auraInt * baseScale, 0.0, 0.18);
        return vec4(col, a);
    }

    // HERO workstation panel: signature dual-zone radiance tailored per workstation light source.
    vec2 p1 = vec2(-0.62, -0.66);
    vec2 p2 = vec2(0.66, 0.66);
    vec2 r1 = vec2(1.25, 1.18);
    vec2 r2 = vec2(1.22, 1.18);
    float w1 = 0.86;
    float w2 = 0.56;

    if (motif == 5) {
        // Thermal Hearth (Furnace / Blast Furnace / Smoker): molten coal glow rising from bottom-center.
        p1 = vec2(0.0, 0.92);
        r1 = vec2(1.22, 1.15);
        w1 = 1.02;
        p2 = vec2(0.55, -0.78);
        r2 = vec2(1.15, 0.95);
        w2 = 0.45;
    } else if (motif == 10) {
        // Beacon Prism: celestial cyan prism beam rising from bottom-center + astral ice top crown.
        p1 = vec2(0.0, 0.82);
        r1 = vec2(1.05, 1.35);
        w1 = 0.98;
        p2 = vec2(0.0, -0.92);
        r2 = vec2(1.25, 0.85);
        w2 = 0.64;
    } else if (motif == 9) {
        // Arcane Astrolabe (Enchanting): upper mystic vortex + bottom-right amethyst pool.
        p1 = vec2(-0.08, -0.52);
        r1 = vec2(1.18, 1.12);
        w1 = 0.96;
        p2 = vec2(0.68, 0.72);
        r2 = vec2(1.18, 1.12);
        w2 = 0.62;
    } else if (motif == 15) {
        // Nautilus Abyssal Spiral: bioluminescent aqua glow from bottom + seafoam surface caustic at top.
        p1 = vec2(0.0, 0.76);
        r1 = vec2(1.20, 1.12);
        w1 = 0.94;
        p2 = vec2(-0.52, -0.80);
        r2 = vec2(1.15, 0.95);
        w2 = 0.56;
    } else if (motif == 6) {
        // Alchemy Sigil (Brewing): elixir glow bottom-left + blaze amber top-right.
        p1 = vec2(-0.56, 0.72);
        r1 = vec2(1.22, 1.15);
        w1 = 0.92;
        p2 = vec2(0.62, -0.68);
        r2 = vec2(1.15, 1.05);
        w2 = 0.58;
    } else if (motif == 4) {
        // Redstone Circuit: central top ruby pulse + warm copper bottom corners.
        p1 = vec2(0.0, -0.78);
        r1 = vec2(1.18, 1.05);
        w1 = 0.88;
        p2 = vec2(0.70, 0.72);
        r2 = vec2(1.15, 1.05);
        w2 = 0.52;
    } else if (motif == 16) {
        // Folio Book / Lectern: warm lamp glow from upper-left reading margin + gentle bottom-right corner sheen.
        p1 = vec2(-0.52, -0.74);
        r1 = vec2(1.32, 1.18);
        w1 = 0.80;
        p2 = vec2(0.58, 0.68);
        r2 = vec2(1.18, 1.12);
        w2 = 0.44;
    } else if (motif == 17) {
        // Timber Grain (Signs / Hanging Signs): soft horizontal ambient wash echoing wood plank reflection.
        p1 = vec2(-0.48, -0.68);
        r1 = vec2(1.38, 1.05);
        w1 = 0.78;
        p2 = vec2(0.54, 0.70);
        r2 = vec2(1.32, 1.05);
        w2 = 0.48;
    } else if (motif == 18) {
        // Command Console: glowing terminal pulse from top-center + subtle circuit sheen in lower corners.
        p1 = vec2(0.0, -0.78);
        r1 = vec2(1.24, 1.08);
        w1 = 0.92;
        p2 = vec2(0.64, 0.72);
        r2 = vec2(1.16, 1.08);
        w2 = 0.50;
    } else if (motif == 19) {
        // Structural Wireframe (Structure / Jigsaw / Test Blocks): crisp technical diagonal studio light.
        p1 = vec2(-0.58, -0.64);
        r1 = vec2(1.25, 1.15);
        w1 = 0.86;
        p2 = vec2(0.62, 0.68);
        r2 = vec2(1.22, 1.14);
        w2 = 0.54;
    } else if (motif == 20) {
        // Realms Crown: sovereign warm top-right radiance + quiet lower-left balance wash.
        p1 = vec2(0.56, -0.78);
        r1 = vec2(1.26, 1.08);
        w1 = 0.84;
        p2 = vec2(-0.58, 0.72);
        r2 = vec2(1.20, 1.10);
        w2 = 0.42;
    } else if (motif == 21) {
        // Network Signal (Multiplayer Showcase): crisp telemetry wash from top-right + calm lower anchor.
        p1 = vec2(0.62, -0.76);
        r1 = vec2(1.28, 1.10);
        w1 = 0.82;
        p2 = vec2(-0.60, 0.70);
        r2 = vec2(1.18, 1.12);
        w2 = 0.40;
    } else if (motif == 22) {
        // Advancement Star: gentle right-anchored celestial wash sweeping across progression inspector.
        p1 = vec2(0.68, -0.18);
        r1 = vec2(1.18, 1.24);
        w1 = 0.84;
        p2 = vec2(-0.62, -0.65);
        r2 = vec2(1.22, 1.10);
        w2 = 0.44;
    } else if (motif == 23) {
        // Death Obelisk: somber top-center crimson bloom + quiet lower ember edge refraction.
        p1 = vec2(0.0, -0.86);
        r1 = vec2(1.28, 1.08);
        w1 = 0.96;
        p2 = vec2(0.0, 0.92);
        r2 = vec2(1.32, 0.95);
        w2 = 0.48;
    } else if (motif == 12) {
        // Nautical Chart / World Exploration: warm compass-rose bloom top-right + horizon wash bottom-left.
        p1 = vec2(0.58, -0.74);
        r1 = vec2(1.26, 1.12);
        w1 = 0.88;
        p2 = vec2(-0.62, 0.68);
        r2 = vec2(1.24, 1.12);
        w2 = 0.56;
    } else if (motif == 24) {
        // Isometric Cube / Workshop Equipment: forge-amber top-right glow + cool steel lower-left balance.
        p1 = vec2(0.62, -0.70);
        r1 = vec2(1.28, 1.15);
        w1 = 0.90;
        p2 = vec2(-0.64, 0.68);
        r2 = vec2(1.24, 1.14);
        w2 = 0.54;
    } else if (motif == 25) {
        // Constellation Spark / Assistant Arcane: celestial top-right radiance + astral lower-left shimmer.
        p1 = vec2(0.56, -0.76);
        r1 = vec2(1.30, 1.16);
        w1 = 0.92;
        p2 = vec2(-0.56, 0.72);
        r2 = vec2(1.28, 1.16);
        w2 = 0.60;
    }

    float d1 = length((uv - p1) / r1);
    float d2 = length((uv - p2) / r2);
    float g1 = pow(max(1.0 - clamp(d1, 0.0, 1.0), 0.0001), 1.85) * w1;
    float g2 = pow(max(1.0 - clamp(d2, 0.0, 1.0), 0.0001), 1.95) * w2;

    // Subtle colored internal glass-edge refraction halo along top & side walls.
    float topDist = localPos.y + halfSize.y;
    float topBand = exp(-max(topDist, 0.0) / 26.0) * 0.42;
    float rimGlow = exp(-max(edgeDist, 0.0) / 15.0) * 0.24;

    // Extra radiant prism shaft for Beacon.
    float shaft = 0.0;
    if (motif == 10) {
        shaft = exp(-abs(uv.x) * 3.8) * smoothstep(-0.95, 0.75, uv.y) * 0.28;
    }

    float totalWeight = g1 + g2 + topBand + rimGlow + shaft;
    vec3 mixedRgb = (auraPrimary.rgb * (g1 + topBand * 0.75 + rimGlow * 0.70 + shaft * 0.75)
        + auraSecondary.rgb * (g2 + topBand * 0.25 + rimGlow * 0.30 + shaft * 0.25))
        / max(totalWeight, 0.0001);

    float alpha = clamp(totalWeight * auraInt * baseScale, 0.0, light ? 0.20 : 0.34);
    return vec4(mixedRgb, alpha);
}

// Computes razor-sharp 1px SDF architectural motif engraving (returns 0..1 intensity).
float computeMotif(vec2 p, vec2 hs, vec2 c, float edgeDist, int motif, int role, float aa) {
    if (motif < 0) {
        return 0.0;
    }
    if (role == 2) {
        // Editorial Header Chip: micro architectural diamond finial on the right end.
        vec2 rightPt = vec2(hs.x - 10.0, 0.0);
        float dDiam = sdDiamond(p - rightPt, 3.6);
        float dLine = sdSegment(p, vec2(hs.x - 24.0, 0.0), vec2(hs.x - 15.5, 0.0));
        return max(stroke(dDiam, 0.55, aa) * 0.78, stroke(dLine, 0.45, aa) * 0.42);
    }

    if (role == 1) {
        // Supporting module (Backpack / Quickbar): restrained architectural corner L-ticks + micro stud.
        float br = cornerLBracket(c, 5.5, 11.0, 0.55, aa);
        float pip = fillSdf(sdBox(c - vec2(5.5, 5.5), vec2(1.2)), aa);
        return max(br * 0.75, pip * 0.85);
    }

    // HERO Panel spatial framing mask: strongest in corners/borders, calm 0.28 watermark in center.
    float perimMask = mix(0.28, 1.0, 1.0 - smoothstep(12.0, 74.0, edgeDist));
    float borderBand = 1.0 - smoothstep(10.0, 34.0, edgeDist);
    float cornerZone = 1.0 - smoothstep(16.0, 56.0, length(c));
    float minDim = min(hs.x, hs.y);
    float m = 0.0;

    if (motif == 0) {
        // STUDIO_DRAFTING (Survival Inventory & Creative): fine 28px drafting grid + 45 deg diagonal + caliper corners.
        vec2 g = abs(fract((p + 14.0) / 28.0) - 0.5) * 28.0;
        float gridLine = stroke(min(g.x, g.y), 0.42, aa) * perimMask * 0.46;
        float diag = stroke((p.x + p.y) * 0.70710678, 0.45, aa) * 0.24;
        float br = cornerLBracket(c, 6.0, 16.0, 0.62, aa);
        float innerTick = stroke(sdSegment(c, vec2(10.0, 10.0), vec2(16.0, 10.0)), 0.45, aa)
            + stroke(sdSegment(c, vec2(10.0, 10.0), vec2(10.0, 16.0)), 0.45, aa);
        float pip = fillSdf(sdDiamond(c - vec2(6.0, 6.0), 2.3), aa);
        m = max(max(gridLine, diag), max(br * 0.92, max(innerTick * 0.55, pip)));
    } else if (motif == 1) {
        // BLUEPRINT_RULER (Crafting Table): 24px blueprint grid + graduated bottom/top ruler ticks + compass arc.
        vec2 g = abs(fract((p + 12.0) / 24.0) - 0.5) * 24.0;
        float gridLine = stroke(min(g.x, g.y), 0.42, aa) * perimMask * 0.48;
        // Graduated ruler ticks along bottom and top margins.
        float tickStep = 10.0;
        float tx = p.x + hs.x;
        float cell = abs(fract(tx / tickStep + 0.5) - 0.5) * tickStep;
        float majorMask = step(abs(fract(tx / (tickStep * 4.0) + 0.5) - 0.5), 0.14);
        float tickH = mix(3.2, 6.4, majorMask);
        float botDist = hs.y - p.y;
        float rulerBot = stroke(cell, 0.48, aa) * step(2.0, botDist) * step(botDist, 2.0 + tickH) * step(14.0, hs.x - abs(p.x));
        // Subtle drafting compass arc sweeping through top-right.
        vec2 arcOrigin = vec2(hs.x * 0.62, -hs.y * 0.58);
        float rArc = length(p - arcOrigin);
        float compass = max(stroke(rArc - minDim * 0.92, 0.50, aa), stroke(rArc - minDim * 0.68, 0.42, aa) * 0.65) * 0.58;
        float br = cornerLBracket(c, 6.0, 14.0, 0.60, aa);
        m = max(max(gridLine, rulerBot * 0.85), max(compass, br * 0.85));
    } else if (motif == 2) {
        // COFFERED_BRASS (Chest): classic inset coffered double frame + 45 deg brass mitered corner gussets + plank hairlines.
        float frameOuter = stroke(sdBox(p, hs - vec2(7.0)), 0.55, aa) * 0.68;
        float gusset = stroke(c.x + c.y - 26.0, 0.58, aa) * step(c.x, 22.0) * step(c.y, 22.0) * 0.92;
        float gusset2 = stroke(c.x + c.y - 21.0, 0.42, aa) * step(c.x, 18.0) * step(c.y, 18.0) * 0.52;
        float stud = fillSdf(sdBox(c - vec2(11.0, 11.0), vec2(1.5)), aa) * 0.92;
        float planks = stroke(abs(fract(p.y / 22.0) - 0.5) * 22.0, 0.40, aa) * perimMask * 0.34;
        m = max(max(frameOuter, planks), max(max(gusset, gusset2), stud));
    } else if (motif == 3) {
        // END_PURPUR_LATTICE (Shulker Box): 45 deg End-City diamond tessellation + vertex pips + double levitation chevrons.
        vec2 rp = vec2(p.x + p.y, p.x - p.y) * 0.70710678;
        float period = 32.0;
        vec2 cell = abs(fract(rp / period + 0.5) - 0.5) * period;
        float lattice = stroke(min(cell.x, cell.y), 0.46, aa) * perimMask * 0.58;
        float vertexPip = fillSdf(sdDiamond(cell, 2.2), aa) * perimMask * 0.65;
        float ch1 = stroke(c.x + c.y - 20.0, 0.62, aa) * step(c.x, 16.0) * step(c.y, 16.0);
        float ch2 = stroke(c.x + c.y - 28.0, 0.52, aa) * step(c.x, 22.0) * step(c.y, 22.0);
        float br = cornerLBracket(c, 5.5, 13.0, 0.55, aa);
        m = max(max(lattice, vertexPip), max(max(ch1, ch2 * 0.72), br * 0.80));
    } else if (motif == 4) {
        // REDSTONE_CIRCUIT (Dispenser / Hopper / Crafter): precision orthogonal PCB traces + 45 deg bends + square vias.
        float outerTrace = stroke(sdBox(p, hs - vec2(8.0)), 0.55, aa) * 0.58;
        // 45 deg chamfered bus lines radiating from each corner inward along X and Y.
        float busH = stroke(sdSegment(c, vec2(8.0, 16.0), vec2(34.0, 16.0)), 0.55, aa);
        float busDiag = stroke(sdSegment(c, vec2(34.0, 16.0), vec2(44.0, 26.0)), 0.55, aa);
        float busH2 = stroke(sdSegment(c, vec2(44.0, 26.0), vec2(68.0, 26.0)), 0.52, aa);
        float busV = stroke(sdSegment(c, vec2(16.0, 8.0), vec2(16.0, 32.0)), 0.55, aa);
        float busVDiag = stroke(sdSegment(c, vec2(16.0, 32.0), vec2(26.0, 42.0)), 0.52, aa);
        float via1 = stroke(sdBox(c - vec2(68.0, 26.0), vec2(2.6)), 0.55, aa);
        float via2 = stroke(sdBox(c - vec2(26.0, 42.0), vec2(2.6)), 0.55, aa);
        float viaCorner = fillSdf(sdBox(c - vec2(8.0, 8.0), vec2(1.8)), aa);
        float traces = max(max(busH, busDiag), max(busH2, max(busV, busVDiag)));
        float vias = max(max(via1, via2), viaCorner);
        // Subtle center logic dot grid.
        vec2 dg = abs(fract((p + 16.0) / 32.0) - 0.5) * 32.0;
        float dotGrid = fillSdf(length(dg) - 1.0, aa) * perimMask * 0.42;
        m = max(max(outerTrace, dotGrid), max(traces * 0.86, vias));
    } else if (motif == 5) {
        // THERMAL_HEARTH (Furnace / Blast Furnace / Smoker): masonry ashlar louvers + rising ember chevrons + riveted corners.
        float rowH = 18.0;
        float rowIdx = floor((p.y + hs.y) / rowH);
        float stagger = mod(rowIdx, 2.0) * 18.0;
        float gy = abs(fract((p.y + hs.y) / rowH) - 0.5) * rowH;
        float gx = abs(fract((p.x + stagger) / 36.0) - 0.5) * 36.0;
        float masonry = stroke(min(gx, gy), 0.42, aa) * borderBand * 0.62;
        // Rising thermal chevron vents near bottom-center.
        float botDist = hs.y - p.y;
        float chev = 0.0;
        if (botDist < 42.0 && abs(p.x) < 76.0) {
            float cy = mod(botDist + abs(p.x) * 0.35, 11.0) - 5.5;
            chev = stroke(cy, 0.52, aa) * (1.0 - smoothstep(8.0, 42.0, botDist)) * (1.0 - smoothstep(32.0, 76.0, abs(p.x)));
        }
        float br = cornerLBracket(c, 6.0, 15.0, 0.62, aa);
        float rivet = fillSdf(length(c - vec2(10.5, 10.5)) - 1.4, aa);
        m = max(max(masonry, chev * 0.72), max(br * 0.90, rivet * 0.85));
    } else if (motif == 6) {
        // ALCHEMY_SIGIL (Brewing Stand): sacred geometric circles + inscribed triangle + orbiting nodes + rising bubbles.
        float R = minDim * 0.66;
        float rOuter = stroke(length(p) - R, 0.58, aa);
        float rInner = stroke(length(p) - R * 0.74, 0.45, aa);
        float tri = stroke(sdEquilateralTriangle(p, R * 0.72), 0.48, aa);
        float triInv = stroke(sdEquilateralTriangle(vec2(p.x, -p.y), R * 0.72), 0.42, aa) * 0.55;
        // 3 subtle orbiting distillation bubbles along left/right margins.
        float b1 = stroke(length(p - vec2(hs.x - 28.0, -hs.y * 0.34)) - 7.5, 0.52, aa);
        float b2 = stroke(length(p - vec2(hs.x - 19.0, -hs.y * 0.05)) - 4.2, 0.48, aa);
        float b3 = stroke(length(p - vec2(-hs.x + 26.0, hs.y * 0.28)) - 6.0, 0.52, aa);
        float sigil = max(max(rOuter, rInner * 0.75), max(tri, triInv)) * 0.62;
        float bubbles = max(max(b1, b2), b3) * 0.78;
        float br = cornerLBracket(c, 6.0, 14.0, 0.58, aa);
        m = max(max(sigil, bubbles), br * 0.85);
    } else if (motif == 7) {
        // FORGED_GUILLOCHE (Anvil / Grindstone / Stonecutter): brushed 45 deg steel micro-hatch + heavy riveted corner plates + lathe arc.
        float diag = abs(fract((p.x - p.y) / 11.0) - 0.5) * 11.0;
        float hatch = stroke(diag, 0.40, aa) * borderBand * 0.56;
        // Heavy chamfered corner iron plates + 3 crisp rivets per corner.
        float plateEdge = stroke(c.x + c.y - 24.0, 0.60, aa) * step(c.x, 20.0) * step(c.y, 20.0);
        float r1 = fillSdf(length(c - vec2(8.0, 8.0)) - 1.35, aa);
        float r2 = fillSdf(length(c - vec2(16.0, 8.0)) - 1.15, aa);
        float r3 = fillSdf(length(c - vec2(8.0, 16.0)) - 1.15, aa);
        // Subtle whetstone / stonecutter circular arc in bottom-right.
        vec2 wheelC = vec2(hs.x * 0.74, hs.y * 0.68);
        float wr = length(p - wheelC);
        float arc = max(stroke(wr - minDim * 0.72, 0.50, aa), stroke(wr - minDim * 0.54, 0.42, aa) * 0.65) * 0.55;
        float br = cornerLBracket(c, 5.5, 18.0, 0.62, aa);
        m = max(max(hatch, arc), max(max(plateEdge * 0.85, br * 0.88), max(r1, max(r2, r3))));
    } else if (motif == 8) {
        // ARMOR_TRIM_FRET (Smithing Table): Minecraft Silence/Spire-inspired stepped geometric fretwork (回字纹) + diamond glint.
        float insetFrame = stroke(sdBox(p, hs - vec2(7.0)), 0.55, aa) * 0.62;
        // Nested labyrinth squares in all 4 corners (classic Armor Trim geometric step motif!).
        float sq1 = stroke(sdBox(c - vec2(15.0, 15.0), vec2(8.5)), 0.58, aa);
        float sq2 = stroke(sdBox(c - vec2(15.0, 15.0), vec2(4.2)), 0.52, aa);
        float stepH = stroke(sdSegment(c, vec2(23.5, 11.0), vec2(44.0, 11.0)), 0.55, aa);
        float stepH2 = stroke(sdSegment(c, vec2(23.5, 16.0), vec2(36.0, 16.0)), 0.48, aa);
        float stepV = stroke(sdSegment(c, vec2(11.0, 23.5), vec2(11.0, 42.0)), 0.55, aa);
        // Repeating stepped meander along top & bottom edges.
        float period = 24.0;
        float mx = abs(fract((p.x + period * 0.5) / period) - 0.5) * period;
        float edgeY = hs.y - abs(p.y);
        float fretBar = stroke(edgeY - 12.0, 0.48, aa) * step(mx, 7.0) * step(38.0, hs.x - abs(p.x));
        float fretDrop = stroke(mx - 7.0, 0.48, aa) * step(8.0, edgeY) * step(edgeY, 12.0) * step(38.0, hs.x - abs(p.x));
        float fretLo = stroke(edgeY - 8.0, 0.48, aa) * step(7.0, mx) * step(38.0, hs.x - abs(p.x));
        float fret = max(max(fretBar, fretDrop), fretLo) * 0.72;
        float corners = max(max(sq1, sq2 * 0.85), max(stepH, max(stepH2 * 0.75, stepV)));
        m = max(max(insetFrame, fret), corners * 0.92);
    } else if (motif == 9) {
        // ARCANE_ASTROLABE (Enchanting Table): concentric astrolabe rings + 24 radial star ticks + 8-point celestial rays + runic diamond corners.
        vec2 center = vec2(0.0, -hs.y * 0.06);
        vec2 q = p - center;
        float r = length(q);
        float R1 = minDim * 0.82;
        float R2 = minDim * 0.64;
        float R3 = minDim * 0.44;
        float rings = max(stroke(r - R1, 0.58, aa), max(stroke(r - R2, 0.48, aa) * 0.80, stroke(r - R3, 0.42, aa) * 0.55));
        float ang = atan(q.y, q.x + 0.00001);
        // 24 precision astrolabe degree ticks between R2 and R1.
        float sector = TAU / 24.0;
        float aMod = abs(mod(ang + sector * 0.5, sector) - sector * 0.5);
        float arcDist = aMod * r;
        float ticks = stroke(arcDist, 0.48, aa) * step(R2, r) * step(r, R1) * 0.72;
        // 8-point subtle celestial rays.
        float raySector = TAU / 8.0;
        float rMod = abs(mod(ang + raySector * 0.5, raySector) - raySector * 0.5);
        float rays = stroke(rMod * r, 0.42, aa) * step(R3 * 0.65, r) * step(r, R1 * 1.15) * 0.42;
        // Ornate diamond runic corner finials.
        float d1 = stroke(sdDiamond(c - vec2(14.0, 14.0), 7.5), 0.58, aa);
        float d2 = fillSdf(sdDiamond(c - vec2(14.0, 14.0), 2.5), aa);
        float br = cornerLBracket(c, 6.0, 18.0, 0.55, aa);
        m = max(max(rings, max(ticks, rays)) * 0.72, max(max(d1, d2), br * 0.85));
    } else if (motif == 10) {
        // BEACON_PRISM (Beacon): 4-step nested pyramid silhouettes from bottom-center + prism sun-rays + crystalline top star.
        float botY = hs.y;
        float pyr = 0.0;
        for (int tier = 0; tier < 4; tier++) {
            float tf = float(tier);
            float w = hs.x * (0.24 + tf * 0.17);
            float h = hs.y * (0.34 + tf * 0.20);
            float stepBox = stroke(sdBox(p - vec2(0.0, botY - h * 0.5), vec2(w, h * 0.5)), 0.50, aa);
            pyr = max(pyr, stepBox * (0.72 - tf * 0.11));
        }
        // Radiant prism rays fanning upward from bottom-center.
        vec2 q = p - vec2(0.0, botY * 0.88);
        float rq = length(q);
        float ang = atan(-q.y, q.x + 0.00001);
        float rayPeriod = PI / 10.0;
        float aMod = abs(mod(ang + rayPeriod * 0.5, rayPeriod) - rayPeriod * 0.5);
        float rays = stroke(aMod * rq, 0.46, aa) * step(22.0, rq) * (1.0 - smoothstep(minDim * 0.6, hs.x * 1.25, rq)) * 0.55;
        // Top-center diamond prism star.
        float star = stroke(sdDiamond(p - vec2(0.0, -hs.y + 16.0), 6.5), 0.55, aa);
        float br = cornerLBracket(c, 6.0, 16.0, 0.58, aa);
        m = max(max(pyr, rays), max(star * 0.85, br * 0.85));
    } else if (motif == 11) {
        // TAPESTRY_TWILL (Loom): woven herringbone twill brocade border + shuttle hairlines + stitched diamond corners.
        float cellSz = 16.0;
        float colIdx = floor(p.x / cellSz);
        float dir = mod(colIdx, 2.0) * 2.0 - 1.0;
        float weave = abs(fract((p.y + p.x * dir) / cellSz) - 0.5) * cellSz;
        float twill = stroke(weave, 0.44, aa) * borderBand * 0.66;
        float borderFrame = stroke(sdBox(p, hs - vec2(9.0)), 0.52, aa) * 0.60;
        float d1 = stroke(sdDiamond(c - vec2(14.0, 14.0), 6.5), 0.55, aa);
        float br = cornerLBracket(c, 5.5, 14.0, 0.55, aa);
        m = max(max(twill, borderFrame), max(d1 * 0.85, br * 0.80));
    } else if (motif == 12) {
        // NAUTICAL_CHART (Cartography Table): latitude/longitude graticule + perimeter degree ticks + 8-point compass rose.
        vec2 g = abs(fract((p + 18.0) / 36.0) - 0.5) * 36.0;
        float graticule = stroke(min(g.x, g.y), 0.42, aa) * perimMask * 0.52;
        float frame = stroke(sdBox(p, hs - vec2(8.0)), 0.52, aa) * 0.65;
        // Compass rose etched in top-right quadrant.
        vec2 roseC = vec2(hs.x - 42.0, -hs.y + 42.0);
        vec2 q = p - roseC;
        float r = length(q);
        float roseRing = stroke(r - 22.0, 0.50, aa);
        float roseInner = stroke(r - 11.0, 0.42, aa) * 0.72;
        float roseCross = max(
            stroke(sdSegment(q, vec2(-28.0, 0.0), vec2(28.0, 0.0)), 0.50, aa),
            stroke(sdSegment(q, vec2(0.0, -28.0), vec2(0.0, 28.0)), 0.50, aa)
        );
        float roseDiag = max(
            stroke(sdSegment(q, vec2(-18.0, -18.0), vec2(18.0, 18.0)), 0.42, aa),
            stroke(sdSegment(q, vec2(-18.0, 18.0), vec2(18.0, -18.0)), 0.42, aa)
        ) * 0.72;
        float rose = max(max(roseRing, roseInner), max(roseCross, roseDiag)) * 0.82;
        m = max(max(graticule, frame), rose);
    } else if (motif == 13) {
        // MERCANTILE_EMERALD (Merchant): faceted diamond-cut emerald tiling + double guild frame + corner cut gems.
        vec2 rp = vec2(p.x + p.y, p.x - p.y) * 0.70710678;
        float period = 30.0;
        vec2 cell = abs(fract(rp / period + 0.5) - 0.5) * period;
        float facet = stroke(min(cell.x, cell.y), 0.44, aa) * borderBand * 0.60;
        float f1 = stroke(sdBox(p, hs - vec2(6.5)), 0.55, aa) * 0.68;
        float f2 = stroke(sdBox(p, hs - vec2(10.5)), 0.42, aa) * 0.42;
        // Cut emerald corner gem.
        float gemOuter = stroke(sdDiamond(c - vec2(13.5, 13.5), 7.5), 0.58, aa);
        float gemInner = stroke(sdDiamond(c - vec2(13.5, 13.5), 3.6), 0.48, aa);
        m = max(max(facet, max(f1, f2)), max(gemOuter * 0.92, gemInner * 0.78));
    } else if (motif == 14) {
        // EQUESTRIAN_QUILT (Horse / Donkey / Llama / Camel): luxury quilted saddle diamond lattice + stitch pips + brass studs.
        vec2 rp = vec2(p.x + p.y, p.x - p.y) * 0.70710678;
        float period = 28.0;
        vec2 cell = abs(fract(rp / period + 0.5) - 0.5) * period;
        float quilt = stroke(min(cell.x, cell.y), 0.46, aa) * perimMask * 0.56;
        float stitchPip = fillSdf(length(cell) - 1.25, aa) * perimMask * 0.65;
        float frame = stroke(sdBox(p, hs - vec2(7.0)), 0.52, aa) * 0.60;
        float stud = fillSdf(length(c - vec2(12.0, 12.0)) - 1.8, aa);
        float br = cornerLBracket(c, 5.5, 14.0, 0.55, aa);
        m = max(max(quilt, stitchPip), max(frame, max(stud * 0.90, br * 0.85)));
    } else if (motif == 15) {
        // NAUTILUS_SPIRAL (15 — Nautilus): true logarithmic chambered Nautilus spiral + subtle ocean wave contours.
        vec2 sc = vec2(0.0, -hs.y * 0.04);
        vec2 q = p - sc;
        float r = length(q);
        float ang = atan(q.y, q.x + 0.00001);
        float k = 0.24;
        // Distance to nearest spiral turn along log-radius: ln(r) - k * (ang + 2*pi*n).
        float spiralPhase = (log(max(r, 1.0)) - k * ang) / (k * TAU);
        float spiralErr = abs(fract(spiralPhase + 0.5) - 0.5) * (k * TAU) * r;
        float maxR = minDim * 0.92;
        float spiralMask = step(5.0, r) * (1.0 - smoothstep(maxR * 0.72, maxR, r));
        float spiralLine = stroke(spiralErr, 0.58, aa) * spiralMask * 0.82;
        // Curved chamber septa radiating every 30 degrees.
        float septaPeriod = TAU / 12.0;
        float septaAng = abs(mod(ang + septaPeriod * 0.5, septaPeriod) - septaPeriod * 0.5);
        float septa = stroke(septaAng * r, 0.42, aa) * step(12.0, r) * spiralMask * 0.42;
        // Gentle oceanic wave contours near bottom edge.
        float botDist = hs.y - p.y;
        float waveY = botDist - 12.0 - sin(p.x * 0.075) * 3.5;
        float wave1 = stroke(waveY, 0.50, aa) * step(10.0, hs.x - abs(p.x));
        float wave2 = stroke(waveY - 7.5, 0.44, aa) * step(16.0, hs.x - abs(p.x)) * 0.65;
        float br = cornerLBracket(c, 6.0, 14.0, 0.55, aa);
        m = max(max(spiralLine, septa), max(max(wave1, wave2) * 0.72, br * 0.82));
    } else if (motif == 16) {
        // FOLIO_BOOK (16 — Book View/Edit/Sign & Lectern): double manuscript margin frame + foliate diamond corners + subtle ruled lines.
        float outerRule = stroke(sdBox(p, hs - vec2(7.0)), 0.55, aa) * 0.68;
        float innerRule = stroke(sdBox(p, hs - vec2(11.5)), 0.42, aa) * 0.42;
        float ruled = stroke(abs(fract((p.y + 12.0) / 24.0) - 0.5) * 24.0, 0.36, aa) * perimMask * 0.28;
        float dCorner = stroke(sdDiamond(c - vec2(13.5, 13.5), 5.8), 0.56, aa);
        float dPip = fillSdf(sdDiamond(c - vec2(13.5, 13.5), 2.1), aa);
        float br = cornerLBracket(c, 5.5, 15.0, 0.58, aa);
        m = max(max(max(outerRule, innerRule), ruled), max(max(dCorner * 0.88, dPip), br * 0.86));
    } else if (motif == 17) {
        // TIMBER_GRAIN (17 — Sign & Hanging Sign): organic horizontal timber fibers + mitered corner joinery pegs.
        float wave = sin(p.x * 0.032 + floor((p.y + hs.y) / 15.0) * 1.9) * 2.2;
        float grain = abs(fract((p.y + wave) / 15.0) - 0.5) * 15.0;
        float fibers = stroke(grain, 0.42, aa) * perimMask * 0.52;
        float frame = stroke(sdBox(p, hs - vec2(7.0)), 0.52, aa) * 0.60;
        float peg = fillSdf(sdBox(c - vec2(11.0, 11.0), vec2(1.6)), aa);
        float br = cornerLBracket(c, 5.5, 14.0, 0.58, aa);
        m = max(max(fibers, frame), max(peg * 0.90, br * 0.84));
    } else if (motif == 18) {
        // COMMAND_CONSOLE (18 — Command Block & Minecart): concentric command-block chamfered circuit bus + logic corner vias.
        float outerBus = stroke(sdBox(p, hs - vec2(7.0)), 0.55, aa) * 0.60;
        float ch1 = stroke(c.x + c.y - 24.0, 0.58, aa) * step(c.x, 19.0) * step(c.y, 19.0);
        float busH = stroke(sdSegment(c, vec2(19.0, 11.0), vec2(54.0, 11.0)), 0.52, aa);
        float busDiag = stroke(sdSegment(c, vec2(54.0, 11.0), vec2(62.0, 19.0)), 0.52, aa);
        float via = stroke(sdBox(c - vec2(64.0, 19.0), vec2(2.4)), 0.55, aa);
        vec2 grid = abs(fract((p + 16.0) / 32.0) - 0.5) * 32.0;
        float lattice = stroke(min(grid.x, grid.y), 0.38, aa) * perimMask * 0.34;
        float cornerDot = fillSdf(sdBox(c - vec2(9.0, 9.0), vec2(1.8)), aa);
        m = max(max(outerBus, lattice), max(max(ch1 * 0.86, max(busH, busDiag) * 0.80), max(via, cornerDot)));
    } else if (motif == 19) {
        // STRUCTURAL_WIREFRAME (19 — Structure / Jigsaw / Test Blocks): technical XYZ bounding-box ticks + interlocking keyway corners.
        vec2 g = abs(fract((p + 14.0) / 28.0) - 0.5) * 28.0;
        float gridLine = stroke(min(g.x, g.y), 0.40, aa) * perimMask * 0.44;
        float outerBox = stroke(sdBox(p, hs - vec2(7.0)), 0.52, aa) * 0.58;
        // Interlocking square keyway notches at all 4 corners.
        float sq1 = stroke(sdBox(c - vec2(13.0, 13.0), vec2(6.5)), 0.56, aa);
        float tickH = stroke(sdSegment(c, vec2(19.5, 13.0), vec2(34.0, 13.0)), 0.52, aa);
        float tickV = stroke(sdSegment(c, vec2(13.0, 19.5), vec2(13.0, 34.0)), 0.52, aa);
        float br = cornerLBracket(c, 5.5, 16.0, 0.58, aa);
        m = max(max(gridLine, outerBox), max(max(sq1 * 0.88, max(tickH, tickV) * 0.78), br * 0.86));
    } else if (motif == 20) {
        // REALMS_CROWN (20 — Minecraft Realms Hub & Hero Cards): sovereign double border, faceted diamond-lattice perimeter, and 3-peak architectural crown watermark.
        float outerFrame = stroke(sdBox(p, hs - vec2(7.0)), 0.55, aa) * 0.68;
        float innerFrame = stroke(sdBox(p, hs - vec2(11.5)), 0.42, aa) * 0.42;
        vec2 rp = vec2(p.x + p.y, p.x - p.y) * 0.70710678;
        float period = 34.0;
        vec2 cell = abs(fract(rp / period + 0.5) - 0.5) * period;
        float lattice = stroke(min(cell.x, cell.y), 0.42, aa) * borderBand * 0.48;
        // Subtle 3-peak architectural crown silhouette anchored near top-right.
        vec2 crownO = vec2(hs.x - 52.0, -hs.y + 34.0);
        vec2 q = p - crownO;
        float baseBar = stroke(sdSegment(q, vec2(-24.0, 10.0), vec2(24.0, 10.0)), 0.58, aa);
        float leftPeak = max(stroke(sdSegment(q, vec2(-22.0, 10.0), vec2(-26.0, -8.0)), 0.55, aa),
                             stroke(sdSegment(q, vec2(-26.0, -8.0), vec2(-11.0, 2.0)), 0.55, aa));
        float midPeak = max(stroke(sdSegment(q, vec2(-11.0, 2.0), vec2(0.0, -14.0)), 0.58, aa),
                            stroke(sdSegment(q, vec2(0.0, -14.0), vec2(11.0, 2.0)), 0.58, aa));
        float rightPeak = max(stroke(sdSegment(q, vec2(11.0, 2.0), vec2(26.0, -8.0)), 0.55, aa),
                              stroke(sdSegment(q, vec2(26.0, -8.0), vec2(22.0, 10.0)), 0.55, aa));
        float jewel = stroke(sdDiamond(q - vec2(0.0, -2.0), 4.0), 0.52, aa);
        float crown = max(max(baseBar, jewel), max(midPeak, max(leftPeak, rightPeak))) * 0.86;
        float cornerGem = max(stroke(sdDiamond(c - vec2(13.5, 13.5), 6.2), 0.56, aa),
                              fillSdf(sdDiamond(c - vec2(13.5, 13.5), 2.2), aa));
        m = max(max(max(outerFrame, innerFrame), lattice), max(crown, cornerGem * 0.88));
    } else if (motif == 21) {
        // NETWORK_SIGNAL (21 — Multiplayer Server Showcase): subtle double frame, meridian globe rings, and radiating signal arcs in top-right corner.
        float outerFrame = stroke(sdBox(p, hs - vec2(7.0)), 0.52, aa) * 0.62;
        float br = cornerLBracket(c, 5.5, 15.0, 0.56, aa);
        vec2 netO = vec2(hs.x - 46.0, -hs.y + 38.0);
        vec2 q = p - netO;
        float r = length(q);
        float globeOuter = stroke(r - 16.0, 0.54, aa);
        float meridian = stroke(length(vec2(q.x * 2.1, q.y)) - 16.0, 0.46, aa) * step(r, 16.6);
        float equator = stroke(q.y, 0.46, aa) * step(abs(q.x), 15.8);
        float latHi = stroke(q.y + 7.5, 0.40, aa) * step(abs(q.x), 13.8) * 0.72;
        float latLo = stroke(q.y - 7.5, 0.40, aa) * step(abs(q.x), 13.8) * 0.72;
        // Radiating signal wave arcs fanning toward upper-left / lower-left.
        float waveSector = step(q.x, 4.0) * step(-18.0, q.y);
        float arc1 = stroke(r - 24.0, 0.48, aa) * waveSector * 0.72;
        float arc2 = stroke(r - 32.0, 0.44, aa) * waveSector * 0.48;
        float hubDot = fillSdf(r - 2.0, aa);
        float emblem = max(max(globeOuter, max(meridian, max(equator, max(latHi, latLo)))), max(max(arc1, arc2), hubDot)) * 0.84;
        m = max(max(outerFrame, br * 0.84), emblem);
    } else if (motif == 22) {
        // ADVANCEMENT_STAR (22 — Advancements & Progression Milestones): precision 8-point celestial star medallion + crisp laurel corner brackets.
        float outerFrame = stroke(sdBox(p, hs - vec2(6.5)), 0.52, aa) * 0.60;
        float br = cornerLBracket(c, 5.0, 14.0, 0.56, aa);
        vec2 starO = vec2(hs.x - min(44.0, hs.x * 0.28), hs.y > 70.0 ? -hs.y + 36.0 : 0.0);
        vec2 q = p - starO;
        float r = length(q);
        float ringOuter = stroke(r - 20.0, 0.50, aa) * 0.78;
        float ringInner = stroke(r - 11.5, 0.44, aa) * 0.62;
        float dMain = stroke(sdDiamond(q, 17.0), 0.54, aa);
        vec2 qRot = vec2(q.x + q.y, q.x - q.y) * 0.70710678;
        float dSub = stroke(sdDiamond(qRot, 13.5), 0.48, aa) * 0.76;
        float core = fillSdf(sdDiamond(q, 3.0), aa);
        float star = max(max(ringOuter, ringInner), max(max(dMain, dSub), core)) * 0.86;
        float cornerPip = fillSdf(sdDiamond(c - vec2(11.0, 11.0), 2.1), aa) * 0.84;
        m = max(max(outerFrame, max(br * 0.84, cornerPip)), star);
    } else if (motif == 23) {
        // DEATH_OBELISK (23 — Living-World Death Dossier): chamfered memorial frame, twin vertical obelisk lines, and subtle fractured-diamond crest.
        float outerFrame = stroke(sdBox(p, hs - vec2(7.0)), 0.54, aa) * 0.66;
        float innerFrame = stroke(sdBox(p, hs - vec2(11.5)), 0.42, aa) * 0.40;
        float chamfer = stroke(c.x + c.y - 24.0, 0.56, aa) * step(c.x, 19.0) * step(c.y, 19.0) * 0.86;
        vec2 crestO = vec2(hs.x - 42.0, -hs.y + 34.0);
        vec2 q = p - crestO;
        float outerD = stroke(sdDiamond(q, 14.0), 0.56, aa);
        float innerD = stroke(sdDiamond(q, 7.5), 0.46, aa) * 0.72;
        float fissure = stroke(sdSegment(q, vec2(-9.0, -9.0), vec2(9.0, 9.0)), 0.50, aa) * 0.76;
        float obeliskBar = stroke(sdSegment(q, vec2(0.0, -18.0), vec2(0.0, 18.0)), 0.44, aa) * 0.58;
        float crest = max(max(outerD, innerD), max(fissure, obeliskBar)) * 0.84;
        m = max(max(outerFrame, innerFrame), max(chamfer, crest));
    } else if (motif == 24) {
        // ISOMETRIC_CUBE (24 — Precision Tool Cube & Workshop Gear): drafting hairline frame, chamfered brackets, and etched isometric cube emblem.
        float outerFrame = stroke(sdBox(p, hs - vec2(6.5)), 0.50, aa) * 0.56;
        float br = cornerLBracket(c, 5.0, 13.0, 0.56, aa);
        float cornerPip = fillSdf(sdBox(c - vec2(9.5, 9.5), vec2(1.3)), aa) * 0.82;
        vec2 grid = abs(fract((p + 16.0) / 32.0) - 0.5) * 32.0;
        float drafting = stroke(min(grid.x, grid.y), 0.36, aa) * borderBand * 0.34;
        float cr = clamp(minDim * 0.28, 12.0, 20.0);
        vec2 cubeO = vec2(hs.x - min(38.0, hs.x * 0.24), -hs.y + min(30.0, hs.y * 0.34));
        vec2 q = p - cubeO;
        float rx = cr * 0.8660254;
        float ry = cr * 0.5;
        vec2 vTop = vec2(0.0, -cr);
        vec2 vTR = vec2(rx, -ry);
        vec2 vBR = vec2(rx, ry);
        vec2 vBot = vec2(0.0, cr);
        vec2 vBL = vec2(-rx, ry);
        vec2 vTL = vec2(-rx, -ry);
        float hexOut = max(
            max(stroke(sdSegment(q, vTop, vTR), 0.54, aa), stroke(sdSegment(q, vTR, vBR), 0.54, aa)),
            max(
                max(stroke(sdSegment(q, vBR, vBot), 0.54, aa), stroke(sdSegment(q, vBot, vBL), 0.54, aa)),
                max(stroke(sdSegment(q, vBL, vTL), 0.54, aa), stroke(sdSegment(q, vTL, vTop), 0.54, aa))
            )
        );
        float innerY = max(
            stroke(sdSegment(q, vec2(0.0), vTL), 0.48, aa),
            max(stroke(sdSegment(q, vec2(0.0), vTR), 0.48, aa), stroke(sdSegment(q, vec2(0.0), vBot), 0.48, aa))
        ) * 0.84;
        float centerPip = fillSdf(length(q) - 1.7, aa);
        float emblem = max(max(hexOut, innerY), centerPip) * 0.86;
        m = max(max(max(outerFrame, drafting), max(br * 0.82, cornerPip)), emblem);
    } else if (motif == 25) {
        // CONSTELLATION_SPARK (25 — Celestial Assistant & Arcane Surfaces): refined 4-point sparkle star, orbital halo, and constellation nodes.
        float outerFrame = stroke(sdBox(p, hs - vec2(7.0)), 0.48, aa) * 0.54;
        float br = cornerLBracket(c, 5.5, 14.0, 0.54, aa);
        vec2 sparkO = vec2(hs.x - min(50.0, hs.x * 0.28), -hs.y + min(48.0, hs.y * 0.24));
        vec2 q = p - sparkO;
        float r = length(q);
        float haloOuter = stroke(r - 23.0, 0.42, aa) * 0.52;
        float haloInner = stroke(r - 12.5, 0.38, aa) * 0.42;
        float starCross = max(
            stroke(sdSegment(q, vec2(-16.0, 0.0), vec2(16.0, 0.0)), 0.56, aa),
            stroke(sdSegment(q, vec2(0.0, -16.0), vec2(0.0, 16.0)), 0.56, aa)
        );
        float starCore = stroke(sdDiamond(q, 6.2), 0.52, aa);
        float starDiag = max(
            stroke(sdSegment(q, vec2(-7.0, -7.0), vec2(7.0, 7.0)), 0.40, aa),
            stroke(sdSegment(q, vec2(-7.0, 7.0), vec2(7.0, -7.0)), 0.40, aa)
        ) * 0.64;
        vec2 n1 = vec2(-32.0, 14.0);
        vec2 n2 = vec2(-18.0, -24.0);
        vec2 n3 = vec2(22.0, 22.0);
        float filaments = max(
            stroke(sdSegment(q, vec2(-10.0, 4.0), n1), 0.38, aa),
            max(stroke(sdSegment(q, vec2(-5.0, -8.0), n2), 0.38, aa), stroke(sdSegment(q, vec2(7.0, 7.0), n3), 0.38, aa))
        ) * 0.48;
        float nodes = max(
            fillSdf(sdDiamond(q - n1, 2.6), aa),
            max(fillSdf(sdDiamond(q - n2, 2.1), aa), fillSdf(sdDiamond(q - n3, 2.4), aa))
        ) * 0.88;
        float emblem = max(max(max(haloOuter, haloInner), max(starCross, max(starCore, starDiag))), max(filaments, nodes)) * 0.88;
        // Companion subtle lower-left constellation pip on tall drawers.
        float lowerSpark = 0.0;
        if (hs.y > 120.0) {
            vec2 lq = p - vec2(-hs.x + 36.0, hs.y - 36.0);
            float lc = max(
                stroke(sdSegment(lq, vec2(-9.0, 0.0), vec2(9.0, 0.0)), 0.46, aa),
                stroke(sdSegment(lq, vec2(0.0, -9.0), vec2(0.0, 9.0)), 0.46, aa)
            );
            float ld = stroke(sdDiamond(lq, 3.8), 0.44, aa);
            lowerSpark = max(lc, ld) * 0.62;
        }
        m = max(max(outerFrame, br * 0.78), max(emblem, lowerSpark));
    }

    // Subtle soft fade right against outer 1.5px edge so engraving sits cleanly inside glass bevel.
    float innerClean = smoothstep(0.5, 3.0, edgeDist);
    return clamp(m * innerClean, 0.0, 1.0);
}

void main() {
    float aa = max(length(fwidth(localPos)) * 0.70710678, 0.0005);
    float dBox = sdBox(localPos, halfSize);
    float cov = clamp(0.5 - dBox / aa, 0.0, 1.0);
    if (cov <= 0.0) {
        discard;
    }

    int motif = int(floor(styleParams.x + 0.5));
    int role = int(floor(styleParams.y + 0.5));
    float auraInt = styleParams.z;
    float motifInt = styleParams.w;
    bool light = lightFlag > 0.5;

    vec2 uv = localPos / max(halfSize, vec2(1.0));
    vec2 c = max(halfSize - abs(localPos), vec2(0.0));
    float edgeDist = min(c.x, c.y);

    vec4 outCol = computeAmbientAura(uv, c, edgeDist, motif, role, auraInt, light);

    float motifCov = computeMotif(localPos, halfSize, c, edgeDist, motif, role, aa);
    if (motifCov > 0.001 && motifInt > 0.001) {
        float peakMotifAlpha = light ? 0.24 : 0.30;
        // Blend primary motif color gently toward secondary accent along diagonal for subtle metallic gleam.
        vec3 etchedRgb = mix(motifCol.rgb, auraSecondary.rgb, clamp(uv.x * 0.30 + uv.y * 0.20 + 0.35, 0.0, 0.55));
        float mAlpha = clamp(motifCov * motifInt * peakMotifAlpha, 0.0, 0.42);
        outCol = blendOver(outCol, vec4(etchedRgb, mAlpha));
    }

    vec4 finalColor = vec4(outCol.rgb, outCol.a * cov) * ColorModulator;
    if (finalColor.a <= 0.001) {
        discard;
    }
    fragColor = finalColor;
}

