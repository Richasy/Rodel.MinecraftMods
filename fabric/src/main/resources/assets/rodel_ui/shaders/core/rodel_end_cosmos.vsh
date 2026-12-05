#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// Screen quad vertex (x, y); z carries highContrast flag (0 or 1).
layout(location = 0) in vec3 Position;
// Deep base tint color (rgba).
layout(location = 1) in vec4 Color;
// Normalized screen UV (0..1, 0..1).
layout(location = 2) in vec2 UV0;
// x = timeSeconds, y = aspect.
layout(location = 3) in vec2 UV3;
// x = leftSplitFraction * 1000, y = scrollProgress * 1000.
layout(location = 4) in ivec2 UV1;
// x = haloCenterY * 1000, y = creditsBlend * 1000.
layout(location = 5) in ivec2 UV2;
// Opacity / intensity multiplier.
layout(location = 6) in float LineWidth;
// Accent color tint (0..1).
layout(location = 7) in vec3 Normal;

layout(location = 0) out vec4 tintColor;
layout(location = 1) out vec2 uv;
layout(location = 2) flat out vec4 cosmosParams; // x = time, y = aspect, z = splitFrac, w = progress
layout(location = 3) flat out vec3 haloMeta;     // x = haloCenterY, y = intensity, z = creditsBlend
layout(location = 4) flat out vec3 accentRgb;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    tintColor = Color;
    uv = UV0;
    cosmosParams = vec4(UV3.x, UV3.y, float(UV1.x) / 1000.0, float(UV1.y) / 1000.0);
    haloMeta = vec3(float(UV2.x) / 1000.0, LineWidth, float(UV2.y) / 1000.0);
    accentRgb = clamp(Normal, 0.0, 1.0);
}
