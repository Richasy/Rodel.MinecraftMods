#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Blur0; // Sharp full-res scene (0px)
uniform sampler2D Blur1; // 1/2-res light optical blur (~4px)
uniform sampler2D Blur2; // 1/4-res medium creamy blur (~12px)
uniform sampler2D Blur3; // 1/8->1/4 deep frosted glass blur (~30px)

layout(std140) uniform ProgressiveParams {
    vec4 ModeAndAnim; // x = styleMode (0=Monument, 1=Swiss, 2=Gallery, 3=FullscreenExpand), y = curtainProgress (0..1), z = lightTheme, w = time
    vec4 TintParams;  // xyz = tint color, w = max tint opacity
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

float quintic(float t) {
    t = clamp(t, 0.0, 1.0);
    return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
}

float ignDither(vec2 px) {
    return fract(52.9829189 * fract(dot(px, vec2(0.06711056, 0.00583715))));
}

vec3 adjustSaturation(vec3 c, float sat) {
    float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));
    return mix(vec3(luma), c, sat);
}

void main() {
    float mode = ModeAndAnim.x;
    float curtain = clamp(ModeAndAnim.y, 0.0, 1.0);
    float isLight = ModeAndAnim.z;

    // RenderPearl screenquad: texCoord.x = 0 (left) -> 1 (right), texCoord.y = 0 (bottom) -> 1 (top).
    float blurAmount = 0.0;
    float tintAmount = 0.0;

    if (mode > 3.5) {
        // FULLSCREEN_DISSOLVE: Smoothly dissolves full-screen frost back to a clear vista
        // when returning from Settings to CENTERED or CINEMATIC Title Screen layouts.
        float e = clamp(curtain, 0.0, 1.0);
        float rightSoft = mix(1.0, 0.90, smoothstep(0.24, 0.85, texCoord.x));
        blurAmount = e * rightSoft;
        float tonalDepth = mix(1.0, 0.86, smoothstep(0.22, 0.55, texCoord.x));
        tintAmount = pow(blurAmount, 0.85) * tonalDepth;
    } else if (mode > 2.5) {
        // FULLSCREEN_EXPAND: Seamlessly expands SWISS_EDITORIAL's left progressive blur
        // (fullEnd=0.22, zeroStart=0.58 at curtain=0.0) across the entire viewport as curtain -> 1.0,
        // and retracts smoothly back to the left rail as curtain -> 0.0 on return.
        float e = clamp(curtain, 0.0, 1.0);
        float fullEnd = mix(0.22, 1.05, e);
        float zeroStart = mix(0.58, 1.48, e);
        float raw = 1.0 - clamp((texCoord.x - fullEnd) / max(0.001, zeroStart - fullEnd), 0.0, 1.0);
        float rightSoft = mix(1.0, 0.90, smoothstep(0.24, 0.85, texCoord.x));
        blurAmount = quintic(raw) * mix(1.0, rightSoft, e);
        float tonalDepth = mix(1.0, 0.86, smoothstep(0.22, 0.55, texCoord.x) * e);
        tintAmount = pow(blurAmount, 0.85) * tonalDepth;
    } else if (mode > 0.5 && mode < 1.5) {
        // SWISS_EDITORIAL: True progressive variable-radius side blur gradient!
        // Blur radius smoothly ramps from ~30px on the left navigation rail (x <= 0.22)
        // continuously down to 0px crystal-sharp vista across x in [0.22 .. 0.58].
        float fullEnd = mix(0.0, 0.22, curtain);
        float zeroStart = mix(0.04, 0.58, curtain);
        float raw = 1.0 - clamp((texCoord.x - fullEnd) / max(0.001, zeroStart - fullEnd), 0.0, 1.0);
        blurAmount = quintic(raw) * curtain;
        // Tint ramps smoothly alongside blur with a gentler tail so there is zero visible band edge.
        tintAmount = pow(blurAmount, 0.85);
    } else if (mode < 0.5) {
        // MONUMENT_CENTER: Subtle progressive ground-mist frost rising from the bottom edge.
        float raw = 1.0 - clamp(texCoord.y / max(0.001, mix(0.04, 0.42, curtain)), 0.0, 1.0);
        blurAmount = quintic(raw) * 0.78 * curtain;
        tintAmount = pow(blurAmount, 0.90);
    } else {
        // GALLERY_STAGE: Delicate bottom-edge progressive frost grounding the sleek gallery dock.
        float raw = 1.0 - clamp(texCoord.y / max(0.001, mix(0.03, 0.24, curtain)), 0.0, 1.0);
        blurAmount = quintic(raw) * 0.70 * curtain;
        tintAmount = pow(blurAmount, 0.90);
    }

    // Continuous 4-level pyramid interpolation:
    // level 0..1 -> sharp (0px) <-> light (4px)
    // level 1..2 -> light (4px) <-> medium (12px)
    // level 2..3 -> medium (12px) <-> deep frosted (30px)
    vec3 c0 = texture(Blur0, texCoord).rgb;
    vec3 col;
    if (blurAmount <= 0.001) {
        col = c0;
    } else {
        float level = clamp(blurAmount * 3.0, 0.0, 3.0);
        if (level < 1.0) {
            vec3 c1 = texture(Blur1, texCoord).rgb;
            col = mix(c0, c1, level);
        } else if (level < 2.0) {
            vec3 c1 = texture(Blur1, texCoord).rgb;
            vec3 c2 = texture(Blur2, texCoord).rgb;
            col = mix(c1, c2, level - 1.0);
        } else {
            vec3 c2 = texture(Blur2, texCoord).rgb;
            vec3 c3 = texture(Blur3, texCoord).rgb;
            col = mix(c2, c3, level - 2.0);
        }

        // Apple-style frosted vibrancy boost prevents blurred sunrise/sky tones from turning muddy grey.
        col = adjustSaturation(col, mix(1.0, isLight > 0.5 ? 1.08 : 1.15, blurAmount));

        // Smooth refractive glass tint ramp ensuring effortless editorial typography contrast.
        vec3 glassTint = isLight > 0.5 ? vec3(0.95, 0.96, 0.98) : TintParams.rgb;
        float expandEase = mode > 2.5 ? clamp(curtain, 0.0, 1.0) : 0.0;
        float maxTint = isLight > 0.5
            ? mix(0.68, 0.74, expandEase)
            : mix(TintParams.w, max(TintParams.w, 0.76), expandEase);
        col = mix(col, glassTint, clamp(tintAmount * maxTint, 0.0, 0.82));

        // Subtle dark atmospheric depth framing on far corners only (never washes out the right vista!).
        float edgeVignette = smoothstep(0.55, 1.15, length((texCoord - 0.5) * vec2(1.15, 1.0))) * 0.14;
        col *= (1.0 - edgeVignette * (1.0 - isLight * 0.7));

        // 1/255 Interleaved Gradient Noise micro-dither completely eliminates 8-bit gradient banding!
        float dither = (ignDither(gl_FragCoord.xy) - 0.5) / 255.0;
        col += vec3(dither);
    }

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
