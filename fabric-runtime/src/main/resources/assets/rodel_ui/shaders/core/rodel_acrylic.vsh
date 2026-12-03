#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// Screen corner (x, y); z carries uniform corner radius.
layout(location = 0) in vec3 Position;
// Acrylic tint color (rgba).
layout(location = 1) in vec4 Color;
// Local offset from box center.
layout(location = 2) in vec2 UV0;
// Box half-width and half-height.
layout(location = 3) in vec2 UV3;
// Normalized screen UV (0..1) of this corner in the blurred backdrop texture.
layout(location = 4) in ivec2 UV1; // packed 0..16384 screen U, V
layout(location = 5) in ivec2 UV2; // x = luminosity (0..1000), y = noiseStrength (0..1000)
layout(location = 6) in float LineWidth; // layer opacity (0..1)
layout(location = 7) in vec3 Normal;    // unused

layout(location = 0) out vec4 tintColor;
layout(location = 1) out vec2 localPos;
layout(location = 2) flat out vec2 halfSize;
layout(location = 3) out vec2 screenUv;
layout(location = 4) flat out vec4 acrylicParams; // x = radius, y = luminosity, z = grain, w = layerOpacity

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    tintColor = Color;
    localPos = UV0;
    halfSize = UV3;
    screenUv = vec2(UV1) / 16384.0;
    acrylicParams = vec4(Position.z, float(UV2.x) / 1000.0, float(UV2.y) / 1000.0, LineWidth);
}
