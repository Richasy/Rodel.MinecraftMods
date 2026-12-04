#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// Screen-space corner (x, y); z carries uniform corner radius in logical px.
layout(location = 0) in vec3 Position;
// Fill spotlight color (RGBA8_UNORM).
layout(location = 1) in vec4 Color;
// Local coordinate relative to box center in logical px.
layout(location = 2) in vec2 UV0;
// Box half-width and half-height in logical px.
layout(location = 3) in vec2 UV3;
// Pointer position relative to box center quantized to quarter-pixels.
layout(location = 4) in ivec2 UV1;
// Packed RGBA8 border light color: x = (r | (g << 8)), y = (b | (a << 8)).
layout(location = 5) in ivec2 UV2;
// Border width in logical px.
layout(location = 6) in float LineWidth;
// x = borderLightR / 320, y = fillLightR / 320, z = pressBloom (0..1).
layout(location = 7) in vec3 Normal;

layout(location = 0) flat out vec4 fillCol;
layout(location = 1) out vec2 localPos;
layout(location = 2) flat out vec2 halfSize;
layout(location = 3) flat out vec2 pointerLocal;
layout(location = 4) flat out vec4 borderCol;
layout(location = 5) flat out vec4 revealParams; // x = cornerRadius, y = borderWidth, z = borderLightR, w = fillLightR
layout(location = 6) flat out float pressBloom;

vec4 unpackColor(ivec2 packed) {
    float r = float(packed.x & 0xFF) / 255.0;
    float g = float((packed.x >> 8) & 0xFF) / 255.0;
    float b = float(packed.y & 0xFF) / 255.0;
    float a = float((packed.y >> 8) & 0xFF) / 255.0;
    return vec4(r, g, b, a);
}

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    fillCol = Color;
    localPos = UV0;
    halfSize = UV3;
    pointerLocal = vec2(UV1) * 0.25;
    borderCol = unpackColor(UV2);
    revealParams = vec4(
        Position.z,
        LineWidth,
        clamp(Normal.x, 0.0, 1.0) * 320.0,
        clamp(Normal.y, 0.0, 1.0) * 320.0
    );
    pressBloom = clamp(Normal.z, 0.0, 1.0);
}
