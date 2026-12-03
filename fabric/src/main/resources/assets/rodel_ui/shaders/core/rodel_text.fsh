#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

void main() {
    float coverage = texture(Sampler0, texCoord0).r;
    if (coverage <= 0.004) {
        discard;
    }
    // Gentle optical contrast gamma compensation for crisp device-pixel strokes on both light and dark themes.
    float lum = dot(vertexColor.rgb, vec3(0.299, 0.587, 0.114));
    float gamma = mix(0.86, 0.94, lum);
    float alpha = pow(coverage, gamma) * vertexColor.a;
    vec4 outCol = vec4(vertexColor.rgb, alpha) * ColorModulator;
    if (outCol.a <= 0.002) {
        discard;
    }
    fragColor = outCol;
}
