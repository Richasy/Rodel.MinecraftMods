#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// Screen-space corner (x, y); z carries spread in logical px.
layout(location = 0) in vec3 Position;
// Shadow color with alpha.
layout(location = 1) in vec4 Color;
// Local coordinate from box center.
layout(location = 2) in vec2 UV0;
// Box half-width and half-height.
layout(location = 3) in vec2 UV3;
// Corner radius in 1/16 px (x), unused (y).
layout(location = 4) in ivec2 UV1;
// Reserved (0, 0).
layout(location = 5) in ivec2 UV2;
// Gaussian blur sigma in logical px.
layout(location = 6) in float LineWidth;
// x = inset (1.0), y = cutout box interior (1.0).
layout(location = 7) in vec3 Normal;

layout(location = 0) out vec4 vertexColor;
layout(location = 1) out vec2 localPos;
layout(location = 2) flat out vec2 halfSize;
layout(location = 3) flat out vec4 shadowParams; // x = radius, y = sigma, z = spread, w = flags
layout(location = 4) flat out vec2 shadowFlags;  // x = inset, y = cutout

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    vertexColor = Color;
    localPos = UV0;
    halfSize = UV3;
    shadowParams = vec4(float(UV1.x) / 16.0, LineWidth, Position.z, 0.0);
    shadowFlags = Normal.xy;
}
