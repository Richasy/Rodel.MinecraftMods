#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// Screen-space vertex (x, y); z carries shape type (0 = capsule segment, 1 = ring/circle, 2 = filled triangle/disc).
layout(location = 0) in vec3 Position;
// Stroke color (rgba).
layout(location = 1) in vec4 Color;
// Local coordinate inside icon 24x24 design space.
layout(location = 2) in vec2 UV0;
// For segment: start point A (x, y). For circle/disc: center (x, y).
layout(location = 3) in vec2 UV3;
// For segment: end point B packed in 1/64 units. For circle: (rx*64, ry*64).
layout(location = 4) in ivec2 UV1;
// Reserved.
layout(location = 5) in ivec2 UV2;
// Half stroke width in 24x24 icon units.
layout(location = 6) in float LineWidth;
layout(location = 7) in vec3 Normal;

layout(location = 0) out vec4 vertexColor;
layout(location = 1) out vec2 localPos;
layout(location = 2) flat out vec2 pA;
layout(location = 3) flat out vec2 pB;
layout(location = 4) flat out vec2 iconParams; // x = halfStroke, y = kind

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    vertexColor = Color;
    localPos = UV0;
    pA = UV3;
    pB = vec2(UV1) / 64.0;
    iconParams = vec2(LineWidth, Position.z);
}
