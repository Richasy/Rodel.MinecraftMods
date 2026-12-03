#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 localPos;
layout(location = 2) flat in vec2 halfSize;
layout(location = 3) flat in vec4 shadowParams; // x = radius, y = sigma, z = spread
layout(location = 4) flat in vec2 shadowFlags;  // x = inset, y = cutout

layout(location = 0) out vec4 fragColor;

float roundedBoxSdf(vec2 p, vec2 b, float r) {
    float cr = min(r, min(b.x, b.y));
    vec2 q = abs(p) - b + cr;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - cr;
}

// Evan Wallace's fast analytical Gaussian rounded-rectangle shadow approximation.
vec2 erfApprox(vec2 x) {
    vec2 s = sign(x);
    vec2 a = abs(x);
    x = 1.0 + (0.278393 + (0.230389 + 0.078108 * (a * a)) * a) * a;
    x *= x;
    return s - s / (x * x);
}

float gaussian1d(float x, float sigma) {
    return exp(-(x * x) / (2.0 * sigma * sigma)) / (2.50662827 * sigma);
}

float shadowIntegralX(float x, float y, float sigma, float corner, vec2 b) {
    float delta = min(b.y - corner - abs(y), 0.0);
    float curved = b.x - corner + sqrt(max(0.0, corner * corner - delta * delta));
    vec2 integral = 0.5 + 0.5 * erfApprox((x + vec2(-curved, curved)) * (0.70710678 / sigma));
    return integral.y - integral.x;
}

float blurredRoundedBox(vec2 p, vec2 b, float corner, float sigma) {
    float low = p.y - b.y;
    float high = p.y + b.y;
    float start = clamp(-3.0 * sigma, low, high);
    float end = clamp(3.0 * sigma, low, high);
    float dy = (end - start) / 8.0;
    float y = start + dy * 0.5;
    float sum = 0.0;
    for (int i = 0; i < 8; i++) {
        sum += shadowIntegralX(p.x, p.y - y, sigma, corner, b) * gaussian1d(y, sigma) * dy;
        y += dy;
    }
    return sum;
}

void main() {
    float aa = max(length(fwidth(localPos)) * 0.70710678, 0.0005);
    float r = shadowParams.x;
    float sigma = max(shadowParams.y, aa * 0.5);
    float spread = shadowParams.z;
    bool inset = shadowFlags.x > 0.5;
    bool cutout = shadowFlags.y > 0.5;

    float boxCov = inset ? clamp(0.5 - roundedBoxSdf(localPos, halfSize, r) / aa, 0.0, 1.0) : 0.0;
    vec2 shape = halfSize + (inset ? -spread : spread);
    float corner = r > 0.0001 ? max(0.0, r + (inset ? -spread : spread)) : 0.0;
    float shadow = (shape.x > 0.0 && shape.y > 0.0)
        ? blurredRoundedBox(localPos, shape, min(corner, min(shape.x, shape.y)), sigma)
        : 0.0;

    // Never punch a hollow hole through an offset drop shadow (cutout only applies to inset shadows).
    float alpha = inset ? boxCov * (1.0 - shadow) : shadow;
    vec4 color = vec4(vertexColor.rgb, vertexColor.a * alpha) * ColorModulator;
    if (color.a <= 0.001) {
        discard;
    }
    fragColor = color;
}
