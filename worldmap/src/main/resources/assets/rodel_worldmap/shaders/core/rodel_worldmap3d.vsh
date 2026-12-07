#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform WorldMapFrameUniforms {
    mat4 MvpMat;
    vec4 LightDir;      // xyz = normalized sun key dir, w = ambient boost
    vec4 KeyColor;      // rgb = warm sun key, w = lightTheme (1=light, 0=dark)
    vec4 RimColor;      // rgb = alpine sky fill / rim, w = highContrast
    vec4 CameraPos;     // xyz = camera pos relative to focus, w = dimensionKind (0=overworld, 1=nether, 2=end)
    vec4 ExtraParams;   // x = clipRadius (blocks), y = clipMode (0=mist, 1=medallion), z = timeSeconds, w = cutawayActive
    vec4 FogColor;      // rgb = atmospheric horizon mist color, w = fogStrength
};

layout(std140) uniform WorldMapChunkUniforms {
    vec4 ChunkOffset;   // xyz = (chunkOrigin - focusPos), w = lodStep (1.0, 2.0, 4.0)
};

layout(location = 0) in vec3 Position;
layout(location = 1) in vec3 Normal;
layout(location = 2) in vec4 Color; // rgb = material albedo, a = baked vertex AO (opaque) or alpha (translucent)
layout(location = 3) in vec2 UV0;   // x = materialClass, y = sun visibility (0..1)
layout(location = 4) in vec2 UV1;   // x = local warm emissive bounce (0..1), y = brickPart (0=block, 1=smooth, 2=baseTrim)

layout(location = 0) out vec3 localBrickPos;
layout(location = 1) out vec3 relWorldPos;
layout(location = 2) out vec3 worldNormal;
layout(location = 3) out vec4 baseColor;
layout(location = 4) out vec2 matInfo;
layout(location = 5) out vec3 extraInfo; // x = localGlow, y = brickPart, z = lodStep

void main() {
    vec3 relPos = Position + ChunkOffset.xyz;
    gl_Position = MvpMat * vec4(relPos, 1.0);
    localBrickPos = Position;
    relWorldPos = relPos;
    worldNormal = normalize(Normal);
    baseColor = Color;
    matInfo = UV0;
    extraInfo = vec3(UV1, max(1.0, ChunkOffset.w));
}
