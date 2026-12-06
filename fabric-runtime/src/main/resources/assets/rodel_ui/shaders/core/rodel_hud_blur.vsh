#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// Screen corner (x, y); z carries feather radius in local logical pixels.
layout(location = 0) in vec3 Position;
// Theme tint color: rgb = glass tint, a = maxTintOpacity.
layout(location = 1) in vec4 Color;
// Local offset from inner rect center (quad expanded by +featherPx on all 4 sides).
layout(location = 2) in vec2 UV0;
// Inner rect half-width and half-height.
layout(location = 3) in vec2 UV3;
// Unclamped screen UV * 16384 (allows negative and >16384 overhangs without linear distortion).
layout(location = 4) in ivec2 UV1;
// x = round(blurStrength * 1000), y = lightTheme ? 1000 : 0.
layout(location = 5) in ivec2 UV2;
// Layer opacity (0..1).
layout(location = 6) in float LineWidth;
layout(location = 7) in vec3 Normal; // unused

layout(location = 0) out vec4 tintColor;
layout(location = 1) out vec2 localPos;
layout(location = 2) flat out vec2 halfSize;
layout(location = 3) out vec2 screenUv;
layout(location = 4) flat out vec4 hudBlurParams; // x = featherPx, y = blurStrength, z = isLight, w = layerOpacity

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    tintColor = Color;
    localPos = UV0;
    halfSize = UV3;
    screenUv = vec2(UV1) / 16384.0;
    hudBlurParams = vec4(Position.z, float(UV2.x) / 1000.0, float(UV2.y) / 1000.0, LineWidth);
}
