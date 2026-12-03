#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 localPos;
layout(location = 2) flat in vec2 halfSize;
layout(location = 3) flat in vec4 borderCol;
layout(location = 4) flat in vec4 bevelCol;
layout(location = 5) flat in vec4 shapeParams; // x = radius, y = borderWidth, z = bevelMode, w = shadowAlpha
layout(location = 6) flat in float glintStrength;

layout(location = 0) out vec4 fragColor;

float roundedBoxSdf(vec2 p, vec2 b, float r) {
    // Negative radius encodes a 45-degree chamfered octagonal cut corner (AAA game UI silhouette!).
    if (r < -0.01) {
        float cut = min(-r, min(b.x, b.y) * 0.65);
        vec2 dBox = abs(p) - b;
        float boxSdf = max(dBox.x, dBox.y);
        float octSdf = (abs(p.x) + abs(p.y) - (b.x + b.y - cut)) * 0.70710678;
        return max(boxSdf, octSdf);
    }
    float clampedR = min(r, min(b.x, b.y));
    vec2 q = abs(p) - b + clampedR;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - clampedR;
}

vec4 blendOver(vec4 dst, vec4 src) {
    float outA = src.a + dst.a * (1.0 - src.a);
    if (outA <= 0.0001) {
        return vec4(0.0);
    }
    vec3 outRgb = (src.rgb * src.a + dst.rgb * dst.a * (1.0 - src.a)) / outA;
    return vec4(outRgb, outA);
}

void main() {
    float radius = shapeParams.x;
    float borderWidth = shapeParams.y;
    float bevelMode = shapeParams.z;
    float shadowAlpha = shapeParams.w;

    // One device pixel in local logical units for resolution-independent antialiasing.
    float aa = max(length(fwidth(localPos)) * 0.70710678, 0.0005);
    float dOuter = roundedBoxSdf(localPos, halfSize, radius);
    float outerCov = clamp(0.5 - dOuter / aa, 0.0, 1.0);
    if (outerCov <= 0.0) {
        discard;
    }

    vec4 col = vertexColor;

    // Distance from the inner border edge into the box interior (positive inside).
    float distLeft = localPos.x + halfSize.x - borderWidth;
    float distRight = halfSize.x - localPos.x - borderWidth;
    float distTop = localPos.y + halfSize.y - borderWidth;
    float distBottom = halfSize.y - localPos.y - borderWidth;

    bool insideBorder = distLeft >= 0.0 && distRight >= 0.0 && distTop >= 0.0 && distBottom >= 0.0;

    // RMCL shallow micro-bevel relief and top-left corner glint (softened on highly rounded pill capsules).
    if (insideBorder && abs(bevelMode) > 0.1 && radius <= 10.0) {
        bool accent = abs(bevelMode) > 0.75;
        bool raised = bevelMode > 0.0;
        float topDepth = accent ? (raised ? 2.0 : 4.0) : (raised ? 1.5 : 3.0);
        float sideDepth = accent ? 2.0 : 1.5;
        float bottomDepth = accent ? (raised ? 4.0 : 1.5) : (raised ? 2.0 : 1.0);

        vec4 lightEdge = vec4(bevelCol.rgb, bevelCol.a);
        vec4 darkEdge = vec4(0.04, 0.08, 0.09, shadowAlpha);

        if (raised) {
            if (distTop < topDepth) {
                col = blendOver(col, lightEdge);
            } else if (distLeft < sideDepth && distBottom >= bottomDepth) {
                col = blendOver(col, vec4(lightEdge.rgb, lightEdge.a * 0.65));
            }
            if (distBottom < bottomDepth) {
                col = blendOver(col, darkEdge);
            } else if (distRight < sideDepth && distTop >= topDepth) {
                col = blendOver(col, vec4(darkEdge.rgb, darkEdge.a * 0.55));
            }
            // Signature RMCL top-left 4px architectural L-glint inside raised buttons.
            if (glintStrength > 0.01 && halfSize.x >= 8.0 && halfSize.y >= 8.0) {
                bool onHGlint = distTop >= 2.0 && distTop < 3.0 && distLeft >= 2.0 && distLeft < 6.0;
                bool onVGlint = distLeft >= 2.0 && distLeft < 3.0 && distTop >= 2.0 && distTop < 6.0;
                if (onHGlint || onVGlint) {
                    col = blendOver(col, vec4(lightEdge.rgb, lightEdge.a * glintStrength * 0.85));
                }
            }
        } else {
            // Pressed / inset depression.
            if (distTop < topDepth) {
                col = blendOver(col, vec4(darkEdge.rgb, min(1.0, shadowAlpha * 1.15)));
            } else if (distLeft < sideDepth) {
                col = blendOver(col, vec4(darkEdge.rgb, shadowAlpha * 0.85));
            }
            if (distBottom < bottomDepth) {
                col = blendOver(col, vec4(lightEdge.rgb, lightEdge.a * 0.5));
            }
        }
    }

    // Crisp SDF border stroke blended inside the outer shape (works identically for rounded AND 45-deg chamfered corners!).
    if (borderWidth > 0.0 && borderCol.a > 0.001) {
        vec2 innerHalf = max(halfSize - vec2(borderWidth), vec2(0.0));
        float innerR = radius < -0.01
            ? min(0.0, radius + borderWidth * 0.65)
            : max(0.0, radius - borderWidth);
        float dInner = roundedBoxSdf(localPos, innerHalf, innerR);
        float innerCov = clamp(0.5 - dInner / aa, 0.0, 1.0);
        float borderMask = clamp(1.0 - innerCov, 0.0, 1.0);
        if (borderMask > 0.001) {
            col = blendOver(col, vec4(borderCol.rgb, borderCol.a * borderMask));
        }
    }

    // Luxury inner ornamental hairline frame (inset 4px) for chamfered hero buttons & relic panels when glintStrength > 0.55.
    if (radius < -2.0 && glintStrength > 0.55 && halfSize.x > 16.0 && halfSize.y > 14.0) {
        vec2 fOuter = halfSize - vec2(4.0);
        vec2 fInner = halfSize - vec2(5.0);
        float rOuter = min(0.0, radius + 2.5);
        float rInner = min(0.0, radius + 3.2);
        float d1 = roundedBoxSdf(localPos, fOuter, rOuter);
        float d2 = roundedBoxSdf(localPos, fInner, rInner);
        float ring = clamp(0.5 - d1 / aa, 0.0, 1.0) * (1.0 - clamp(0.5 - d2 / aa, 0.0, 1.0));
        if (ring > 0.001) {
            col = blendOver(col, vec4(bevelCol.rgb, bevelCol.a * 0.42 * ring));
        }
    }

    vec4 outColor = vec4(col.rgb, col.a * outerCov) * ColorModulator;
    if (outColor.a <= 0.001) {
        discard;
    }
    fragColor = outColor;
}
