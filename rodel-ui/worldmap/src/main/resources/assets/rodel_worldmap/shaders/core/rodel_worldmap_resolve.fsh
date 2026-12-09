#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

void main() {
    // Crisp 4-tap Rotated Grid Super-Sampling (RGSS) resolve for the fullscreen 3D miniature world map.
    vec2 dx = dFdx(texCoord0);
    vec2 dy = dFdy(texCoord0);
    vec4 s0 = texture(Sampler0, texCoord0 + dx * 0.125 + dy * 0.375);
    vec4 s1 = texture(Sampler0, texCoord0 - dx * 0.125 - dy * 0.375);
    vec4 s2 = texture(Sampler0, texCoord0 + dx * 0.375 - dy * 0.125);
    vec4 s3 = texture(Sampler0, texCoord0 - dx * 0.375 + dy * 0.125);
    vec4 sum = (s0 + s1 + s2 + s3) * 0.25;
    float a = clamp(sum.a, 0.0, 1.0);
    vec3 rgb = a > 0.0005 ? clamp(sum.rgb / a, 0.0, 1.0) : vec3(0.0);
    fragColor = vec4(rgb, a) * vertexColor * ColorModulator;
}
