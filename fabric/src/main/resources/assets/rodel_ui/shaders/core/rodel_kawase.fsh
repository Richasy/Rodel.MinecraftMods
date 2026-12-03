#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform KawaseParams {
    vec4 TexelAndMode; // xy = 1/srcSize, z = offset, w = 0 (downsample) or 1 (upsample)
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 hp = TexelAndMode.xy * TexelAndMode.z;
    if (TexelAndMode.w < 0.5) {
        // Dual-Kawase 5-tap downsample filter.
        vec4 sum = texture(InSampler, texCoord) * 4.0;
        sum += texture(InSampler, texCoord - hp);
        sum += texture(InSampler, texCoord + hp);
        sum += texture(InSampler, texCoord + vec2(hp.x, -hp.y));
        sum += texture(InSampler, texCoord + vec2(-hp.x, hp.y));
        fragColor = vec4((sum / 8.0).rgb, 1.0);
    } else {
        // Dual-Kawase 8-tap upsample tent filter for smooth frosted glass bokeh.
        vec4 sum = texture(InSampler, texCoord + vec2(-hp.x * 2.0, 0.0));
        sum += texture(InSampler, texCoord + vec2(-hp.x, hp.y)) * 2.0;
        sum += texture(InSampler, texCoord + vec2(0.0, hp.y * 2.0));
        sum += texture(InSampler, texCoord + vec2(hp.x, hp.y)) * 2.0;
        sum += texture(InSampler, texCoord + vec2(hp.x * 2.0, 0.0));
        sum += texture(InSampler, texCoord + vec2(hp.x, -hp.y)) * 2.0;
        sum += texture(InSampler, texCoord + vec2(0.0, -hp.y * 2.0));
        sum += texture(InSampler, texCoord + vec2(-hp.x, -hp.y)) * 2.0;
        fragColor = vec4((sum / 12.0).rgb, 1.0);
    }
}
