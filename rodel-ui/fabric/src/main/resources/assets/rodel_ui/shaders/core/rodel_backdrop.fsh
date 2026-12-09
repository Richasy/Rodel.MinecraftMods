#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D VistaSampler;

layout(std140) uniform BackdropParams {
    vec4 ViewAndAspect; // x = screenAspect, y = imageAspect, z = timeSeconds, w = lightTheme
    vec4 MotionParams;  // x = parallaxX, y = parallaxY, z = zoomScale, w = unused
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    float screenAspect = max(0.25, ViewAndAspect.x);
    float imageAspect = max(0.25, ViewAndAspect.y);
    float t = ViewAndAspect.z;

    // RenderPearl screenquad has texCoord.y = 1 at top of screen, while uploaded PNG row 0 is top.
    vec2 screenUv = vec2(texCoord.x, 1.0 - texCoord.y);

    // Aspect-cover framing so the vista fills any aspect ratio cleanly without stretching.
    vec2 centered = screenUv - 0.5;
    if (screenAspect > imageAspect) {
        centered.y *= imageAspect / screenAspect;
    } else {
        centered.x *= screenAspect / imageAspect;
    }

    // Living Ken-Burns slow breathing zoom + gentle orbital drift + 2.5D pointer parallax.
    float zoom = max(1.04, MotionParams.z + sin(t * 0.14) * 0.014);
    centered /= zoom;

    vec2 ambientPan = vec2(sin(t * 0.11) * 0.010, cos(t * 0.085) * 0.007);
    vec2 parallax = vec2(-MotionParams.x * 0.016, -MotionParams.y * 0.011);

    vec2 sampleUv = clamp(centered + 0.5 + ambientPan + parallax, vec2(0.002), vec2(0.998));

    // 4-tap RGSS supersampling filter keeps the 4K (3840x2560) vista razor-sharp on 4K displays
    // AND silky-clean with zero moire shimmer when downscaled to 1080p/720p!
    vec2 dx = dFdx(sampleUv);
    vec2 dy = dFdy(sampleUv);
    vec3 col =
        texture(VistaSampler, sampleUv + dx * 0.125 + dy * 0.375).rgb +
        texture(VistaSampler, sampleUv - dx * 0.125 - dy * 0.375).rgb +
        texture(VistaSampler, sampleUv + dx * 0.375 - dy * 0.125).rgb +
        texture(VistaSampler, sampleUv - dx * 0.375 + dy * 0.125).rgb;
    col *= 0.25;

    // Subtle atmospheric warmth breathing so the 4K painted vista feels genuinely alive.
    float sunBreath = 1.0 + sin(t * 0.22) * 0.014;
    col *= vec3(sunBreath, 1.0 + sin(t * 0.22) * 0.007, 1.0);

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
