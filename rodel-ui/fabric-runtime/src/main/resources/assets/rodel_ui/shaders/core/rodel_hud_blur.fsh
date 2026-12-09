#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0; // Blur1 (~4px, half-res downsample)
uniform sampler2D Sampler1; // Blur2 (~12px, quarter-res downsample)

layout(location = 0) in vec4 tintColor;
layout(location = 1) in vec2 localPos;
layout(location = 2) flat in vec2 halfSize;
layout(location = 3) in vec2 screenUv;
layout(location = 4) flat in vec4 hudBlurParams; // x = featherPx, y = blurStrength, z = isLight, w = layerOpacity

layout(location = 0) out vec4 fragColor;

float Q(float x) {
    x = clamp(x, 0.0, 1.0);
    return x * x * x * (x * (6.0 * x - 15.0) + 10.0);
}

float ignDither(vec2 px) {
    return fract(52.9829189 * fract(dot(px, vec2(0.06711056, 0.00583715))));
}

vec3 adjustSaturation(vec3 c, float sat) {
    float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));
    return mix(vec3(luma), c, sat);
}

void main() {
    float rawFeather = hudBlurParams.x;
    float blurStrength = clamp(hudBlurParams.y, 0.0, 1.0);
    float isLight = hudBlurParams.z;
    float layerOpacity = clamp(hudBlurParams.w, 0.0, 1.0);

    vec2 uv = clamp(screenUv, vec2(0.002), vec2(0.998));
    vec3 b1 = texture(Sampler0, uv).rgb;
    vec3 b2 = texture(Sampler1, uv).rgb;

    if (rawFeather < -0.5) {
        // Borderless bottom-edge progressive optical atmosphere (Title-Screen progressive blur sibling):
        // Continuously transitions from 100% crystal-sharp transparent world at the upper edge to a
        // subtle, boundary-free creamy optical breath anchored along the bottom viewport edge.
        float v = clamp((localPos.y + halfSize.y) / max(2.0 * halfSize.y, 1.0), 0.0, 1.0);
        float hx = abs(localPos.x) / max(halfSize.x, 1.0);
        // Gentle horizon arch lifts slightly behind the centered hotbar while tapering smoothly to edges.
        float arch = mix(1.0, 0.48, Q(clamp((hx - 0.12) / 0.88, 0.0, 1.0)));
        float startV = (1.0 - arch) * 0.32;
        float vShaped = clamp((v - startV) / max(0.001, 1.0 - startV), 0.0, 1.0);

        float env = Q(vShaped);
        float a = layerOpacity * pow(env, 1.55) * 0.88;
        if (a <= 0.002) {
            discard;
        }
        float k = Q(clamp((vShaped - 0.25) / 0.75, 0.0, 1.0)) * blurStrength;
        vec3 blurred = mix(b1, b2, k);

        vec3 glass;
        if (isLight < 0.5) {
            vec3 vibrant = adjustSaturation(blurred, mix(1.0, 1.12, env));
            float tintBlend = clamp(tintColor.a * pow(env, 1.55), 0.0, 0.38);
            glass = mix(vibrant, tintColor.rgb, tintBlend);
        } else {
            vec3 calibrated = adjustSaturation(blurred, mix(1.0, 1.04, env));
            float tintBlend = clamp(tintColor.a * pow(env, 1.55), 0.0, 0.38);
            glass = mix(calibrated, tintColor.rgb, tintBlend);
        }
        float dither = (ignDither(gl_FragCoord.xy) - 0.5) / 255.0;
        glass += vec3(dither);
        fragColor = vec4(clamp(glass, 0.0, 1.0), a) * ColorModulator;
        return;
    }

    // Localized feathered pad mode for floating corner/banner HUD clusters.
    float featherPx = max(rawFeather, 1.0);
    vec2 q = abs(localPos) - halfSize;
    float d = min(max(q.x, q.y), 0.0) + length(max(q, 0.0));
    float t = clamp(1.0 - max(d, 0.0) / featherPx, 0.0, 1.0);

    float u = Q(t);
    float a = layerOpacity * u;
    if (a <= 0.002) {
        discard;
    }

    float k = Q(clamp((t - 0.15) / 0.85, 0.0, 1.0)) * blurStrength;
    vec3 blurred = mix(b1, b2, k);

    vec3 glass;
    if (isLight < 0.5) {
        vec3 vibrant = adjustSaturation(blurred, mix(1.0, 1.08, u));
        float tintBlend = clamp(tintColor.a * pow(u, 1.15), 0.0, 0.80);
        glass = mix(vibrant, tintColor.rgb, tintBlend);
    } else {
        vec3 calibrated = adjustSaturation(blurred, mix(1.0, 0.72, u));
        float tintBlend = clamp(tintColor.a * pow(u, 1.15), 0.0, 0.72);
        glass = mix(calibrated, tintColor.rgb, tintBlend);
    }

    // 1/255 Interleaved Gradient Noise micro-dither eliminates 8-bit feather banding.
    float dither = (ignDither(gl_FragCoord.xy) - 0.5) / 255.0;
    glass += vec3(dither);

    fragColor = vec4(clamp(glass, 0.0, 1.0), a) * ColorModulator;
}
