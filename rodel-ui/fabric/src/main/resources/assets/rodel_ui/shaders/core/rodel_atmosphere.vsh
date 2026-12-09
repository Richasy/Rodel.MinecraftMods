#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// Screen quad vertex (x, y); z carries styleMode (0=Aether Fantasy, 1=Obsidian Cyber, 2=Golden Relic).
layout(location = 0) in vec3 Position;
// Primary atmospheric tint color (rgba).
layout(location = 1) in vec4 Color;
// Normalized screen UV (0..1, 0..1).
layout(location = 2) in vec2 UV0;
// Secondary accent glow color & intensity: x = timeSeconds, y = aspect.
layout(location = 3) in vec2 UV3;
// Cursor parallax packed in 1/1000 units (-1000..1000).
layout(location = 4) in ivec2 UV1;
// Reserved.
layout(location = 5) in ivec2 UV2;
// Accent hue/intensity param.
layout(location = 6) in float LineWidth;
// Accent RGB color (0..1 in Normal).
layout(location = 7) in vec3 Normal;

layout(location = 0) out vec4 tintColor;
layout(location = 1) out vec2 uv;
layout(location = 2) flat out vec4 atmosParams; // x = time, y = aspect, z = styleMode, w = intensity
layout(location = 3) flat out vec2 parallax;
layout(location = 4) flat out vec3 accentRgb;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    tintColor = Color;
    uv = UV0;
    atmosParams = vec4(UV3.x, UV3.y, Position.z, LineWidth);
    parallax = vec2(UV1) / 1000.0;
    accentRgb = clamp(Normal, 0.0, 1.0);
}
