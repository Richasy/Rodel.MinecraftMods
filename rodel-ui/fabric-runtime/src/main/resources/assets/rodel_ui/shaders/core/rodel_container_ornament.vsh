#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// Screen-space corner (x, y); z carries panelRole (0 = HERO, 1 = SUPPORT, 2 = HEADER).
layout(location = 0) in vec3 Position;
// Primary station aura color (RGBA8_UNORM).
layout(location = 1) in vec4 Color;
// Local coordinate relative to box center in logical px.
layout(location = 2) in vec2 UV0;
// Box half-width and half-height in logical px.
layout(location = 3) in vec2 UV3;
// Packed RGBA8 secondary aura color: x = (r | (g << 8)), y = (b | (a << 8)).
layout(location = 4) in ivec2 UV1;
// Packed RGBA8 engraved motif color: x = (r | (g << 8)), y = (b | (a << 8)).
layout(location = 5) in ivec2 UV2;
// Motif identifier (0..15) encoded as float.
layout(location = 6) in float LineWidth;
// x = auraIntensity (0..1), y = motifIntensity (0..1), z = lightThemeFlag (0 or 1).
layout(location = 7) in vec3 Normal;

layout(location = 0) flat out vec4 auraPrimary;
layout(location = 1) out vec2 localPos;
layout(location = 2) flat out vec2 halfSize;
layout(location = 3) flat out vec4 auraSecondary;
layout(location = 4) flat out vec4 motifCol;
layout(location = 5) flat out vec4 styleParams; // x = motifId, y = panelRole, z = auraIntensity, w = motifIntensity
layout(location = 6) flat out float lightFlag;

vec4 unpackColor(ivec2 packed) {
    float r = float(packed.x & 0xFF) / 255.0;
    float g = float((packed.x >> 8) & 0xFF) / 255.0;
    float b = float(packed.y & 0xFF) / 255.0;
    float a = float((packed.y >> 8) & 0xFF) / 255.0;
    return vec4(r, g, b, a);
}

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    auraPrimary = Color;
    localPos = UV0;
    halfSize = UV3;
    auraSecondary = unpackColor(UV1);
    motifCol = unpackColor(UV2);
    styleParams = vec4(
        LineWidth,
        Position.z,
        clamp(Normal.x, 0.0, 1.0),
        clamp(Normal.y, 0.0, 1.0)
    );
    lightFlag = clamp(Normal.z, 0.0, 1.0);
}

