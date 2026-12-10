#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:oit.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec4 ghostColor;
layout(location = 1) in vec2 ghostUv;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

void main() {
    vec4 texel = texture(Sampler0, ghostUv);
    if (texel.a < 0.01 || ghostColor.a < 0.001) {
        discard;
    }
    vec4 color = texel * ghostColor;
    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #elif defined(OIT_ACCUMULATE)
    fragColor = sampleColorForAccumulation(color);
    #else
    fragColor = color;
    #endif
}
