#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DioramaUniforms {
    mat4 MvpMat;
    vec4 LightDir;      // xyz normalized warm sunlight direction, w = ambient boost
    vec4 KeyColor;      // rgb warm sun key color, w = lightTheme flag (1=light, 0=dark)
    vec4 RimColor;      // rgb alpine sky fill / rim color, w = highContrast flag
    vec4 ExtraParams;   // x = sweepPos (-2..2), y = time, z = sweepIntensity, w = dimensionKind (0=overworld, 1=nether, 2=end)
};

layout(location = 0) in vec3 Position;
layout(location = 1) in vec3 Normal;
layout(location = 2) in vec4 Color; // rgb = material albedo, a = baked vertex AO (opaque) or alpha (translucent)
layout(location = 3) in vec2 UV0;   // x = materialClass, y = raytraced sun visibility (0..1)
layout(location = 4) in vec2 UV1;   // x = local warm emissive bounce (0..1), y = brickPart (0=block, 1=stud, 2=baseTrim)

layout(location = 0) out vec3 worldPos;
layout(location = 1) out vec3 worldNormal;
layout(location = 2) out vec4 baseColor;
layout(location = 3) out vec2 matInfo;
layout(location = 4) out vec2 extraInfo;

void main() {
    gl_Position = MvpMat * vec4(Position, 1.0);
    worldPos = Position;
    worldNormal = normalize(Normal);
    baseColor = Color;
    matInfo = UV0;
    extraInfo = UV1;
}
