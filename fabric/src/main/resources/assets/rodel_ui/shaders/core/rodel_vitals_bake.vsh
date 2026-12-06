#version 330
#extension GL_ARB_separate_shader_objects : require

// Direct clip-space NDC cell quad position (x, y in [-1, 1]).
layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
// Normalized [0, 1]^2 UV sampling the 192x192 3D voxel scratch target.
layout(location = 2) in vec2 UV0;

layout(location = 0) out vec4 vertexColor;
layout(location = 1) out vec2 texCoord0;

void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    vertexColor = Color;
    texCoord0 = UV0;
}
