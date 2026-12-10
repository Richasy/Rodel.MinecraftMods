#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 5) in vec3 Normal;

layout(location = 0) out vec4 ghostColor;
layout(location = 1) out vec2 ghostUv;

invariant gl_Position;

void main() {
    // Inset each face along its outward normal so half-slabs, stairs, and real terrain faces never z-fight.
    gl_Position = ProjMat * ModelViewMat * vec4(Position - Normal * 0.001, 1.0);
    ghostColor = Color * ColorModulator;
    ghostUv = UV0;
}
