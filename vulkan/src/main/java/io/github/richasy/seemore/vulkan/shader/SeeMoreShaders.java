package io.github.richasy.seemore.vulkan.shader;

/**
 * GLSL 460 -> SPIR-V 1.5 shader sources for SeeMore's GPU-driven Vulkan 1.2 LOD pipeline.
 *
 * <p>All graphics shaders match Minecraft 26.3 RenderPearl conventions:
 * Reverse-Z {@code D32_FLOAT} ({@code near = 1.0, far = 0.0, GREATER_THAN_OR_EQUAL}),
 * positive viewport {@code (0, 0, w, h)}, and {@code VK_FRONT_FACE_CLOCKWISE}.
 */
public final class SeeMoreShaders {
    private SeeMoreShaders() {
    }

    /**
     * GPU Compute Culler:
     * 1. Watertight parent-quantized LOD selection (zero overlapping LOD shells, zero cracks).
     * 2. 6-plane frustum AABB culling in camera-relative world coordinates.
     * 3. 6-direction backface bucket culling (+Y/-Y/+Z/-Z/+X/-X).
     * 4. Atomic VkDrawIndexedIndirectCommand + DrawMeta emission for opaque & translucent passes.
     */
    public static final String CULL_COMPUTE_GLSL = """
            #version 460
            layout(local_size_x = 64, local_size_y = 1, local_size_z = 1) in;

            struct GpuSectionHeader {
                ivec4 originAndLod;    // xyz = world block origin, w = lod | (active << 8) | (hasParent << 9) | (hasChildren << 10)
                uvec4 aabbAndBase;     // x = minX | minY<<8 | minZ<<16 | maxX<<24, y = maxY | maxZ<<8, z = quadBase, w = transCount
                uvec4 opaqueCounts0;   // +Y, -Y, +Z, -Z
                uvec4 opaqueCounts1;   // +X, -X, reserved0, reserved1
            };

            struct DrawIndexedIndirectCmd {
                uint indexCount;
                uint instanceCount;
                uint firstIndex;
                int  vertexOffset;
                uint firstInstance;
            };

            struct GpuDrawMeta {
                uint sectionIndex;
                uint quadOffset;
                uint faceDirAndFlags;
                uint lodScale;
            };

            layout(std430, set = 0, binding = 1) readonly buffer SectionTableSSBO {
                GpuSectionHeader sections[];
            };

            layout(std430, set = 0, binding = 3) writeonly buffer OpaqueIndirectSSBO {
                DrawIndexedIndirectCmd opaqueCmds[];
            };

            layout(std430, set = 0, binding = 4) writeonly buffer OpaqueMetaSSBO {
                GpuDrawMeta opaqueMetas[];
            };

            layout(std430, set = 0, binding = 5) writeonly buffer TranslucentIndirectSSBO {
                DrawIndexedIndirectCmd transCmds[];
            };

            layout(std430, set = 0, binding = 6) writeonly buffer TranslucentMetaSSBO {
                GpuDrawMeta transMetas[];
            };

            layout(std430, set = 0, binding = 7) buffer DrawCountSSBO {
                uint opaqueDrawCount;
                uint translucentDrawCount;
                uint visibleSections;
                uint frustumCulledSections;
                uint visibleQuads;
                uint maxOpaqueDraws;
                uint maxTranslucentDraws;
                uint lodCulledSections;
            };

            layout(std140, set = 0, binding = 8) uniform FrameUniformUBO {
                mat4 viewProjInfReverseZ;
                vec4 frustumPlanes[6];
                ivec4 camOriginAndCount;       // xyz = camBlock, w = sectionCapacity
                vec4 camFracAndNear;           // xyz = camFrac, w = zNear
                vec4 vanillaRangeAndLodDist;   // x = vanillaFar, y = fadeStart, z = fadeEnd, w = maxLodDist
                vec4 fogColor;
                vec4 fogParams;                // x = envStart, y = envEnd, z = rdStart, w = rdEnd
                vec4 lightingAndSplit;         // x = skyBrightness, y = ambientMin, z = baseSplitDist, w = timeSec
            };

            bool aabbOutsideFrustum(vec3 bMin, vec3 bMax) {
                for (int i = 0; i < 6; i++) {
                    vec4 p = frustumPlanes[i];
                    vec3 positive = vec3(
                        p.x >= 0.0 ? bMax.x : bMin.x,
                        p.y >= 0.0 ? bMax.y : bMin.y,
                        p.z >= 0.0 ? bMax.z : bMin.z
                    );
                    if (dot(p.xyz, positive) + p.w < 0.0) {
                        return true;
                    }
                }
                return false;
            }

            float horizontalDistToOriginCenter(ivec3 origin, float halfSpan) {
                vec2 delta = (vec2(origin.xz - camOriginAndCount.xz) + vec2(halfSpan)) - camFracAndNear.xz;
                return length(delta);
            }

            void main() {
                uint idx = gl_GlobalInvocationID.x;
                if (idx >= uint(camOriginAndCount.w)) {
                    return;
                }

                GpuSectionHeader sec = sections[idx];
                uint flags = uint(sec.originAndLod.w);
                if ((flags & 256u) == 0u) {
                    return;
                }

                uint lod = flags & 15u;
                bool hasParent = (flags & 512u) != 0u;
                bool hasChildren = (flags & 1024u) != 0u;
                uint lodScale = 1u << lod;
                float span = float(32u * lodScale);

                float baseSplit = max(lightingAndSplit.z, 192.0);
                if (lod > 0u && hasChildren) {
                    float selfDist = horizontalDistToOriginCenter(sec.originAndLod.xyz, span * 0.5);
                    float splitRadius = baseSplit * float(1u << (lod - 1u));
                    if (selfDist < splitRadius) {
                        atomicAdd(lodCulledSections, 1u);
                        return;
                    }
                }
                if (hasParent) {
                    int parentSpan = int(64u * lodScale);
                    ivec3 parentOrigin = ivec3(floor(vec3(sec.originAndLod.xyz) / float(parentSpan))) * parentSpan;
                    float parentDist = horizontalDistToOriginCenter(parentOrigin, float(parentSpan) * 0.5);
                    float parentSplitRadius = baseSplit * float(1u << lod);
                    if (parentDist >= parentSplitRadius) {
                        atomicAdd(lodCulledSections, 1u);
                        return;
                    }
                }

                uint p0 = sec.aabbAndBase.x;
                uint p1 = sec.aabbAndBase.y;
                vec3 lMin = vec3(float(p0 & 255u), float((p0 >> 8u) & 255u), float((p0 >> 16u) & 255u));
                vec3 lMax = vec3(float((p0 >> 24u) & 255u), float(p1 & 255u), float((p1 >> 8u) & 255u));

                vec3 relOrigin = vec3(sec.originAndLod.xyz - camOriginAndCount.xyz) - camFracAndNear.xyz;
                vec3 bMin = relOrigin + lMin * float(lodScale);
                vec3 bMax = relOrigin + lMax * float(lodScale);

                vec2 closestXZ = clamp(vec2(0.0), bMin.xz, bMax.xz);
                if (length(closestXZ) > vanillaRangeAndLodDist.w) {
                    atomicAdd(frustumCulledSections, 1u);
                    return;
                }

                if (aabbOutsideFrustum(bMin, bMax)) {
                    atomicAdd(frustumCulledSections, 1u);
                    return;
                }

                uint counts[6] = uint[6](
                    sec.opaqueCounts0.x,
                    sec.opaqueCounts0.y,
                    sec.opaqueCounts0.z,
                    sec.opaqueCounts0.w,
                    sec.opaqueCounts1.x,
                    sec.opaqueCounts1.y
                );

                bool faceVisible[6] = bool[6](
                    bMin.y <= 0.0,
                    bMax.y >= 0.0,
                    bMin.z <= 0.0,
                    bMax.z >= 0.0,
                    bMin.x <= 0.0,
                    bMax.x >= 0.0
                );

                uint runningOffset = sec.aabbAndBase.z;
                uint emittedAny = 0u;
                uint sectionQuads = 0u;

                for (uint d = 0u; d < 6u; d++) {
                    uint c = counts[d];
                    if (c > 0u && faceVisible[d]) {
                        uint slot = atomicAdd(opaqueDrawCount, 1u);
                        if (slot < maxOpaqueDraws) {
                            opaqueCmds[slot].indexCount = c * 6u;
                            opaqueCmds[slot].instanceCount = 1u;
                            opaqueCmds[slot].firstIndex = 0u;
                            opaqueCmds[slot].vertexOffset = 0;
                            opaqueCmds[slot].firstInstance = slot;

                            opaqueMetas[slot].sectionIndex = idx;
                            opaqueMetas[slot].quadOffset = runningOffset;
                            opaqueMetas[slot].faceDirAndFlags = d;
                            opaqueMetas[slot].lodScale = lodScale;
                            emittedAny = 1u;
                            sectionQuads += c;
                        }
                    }
                    runningOffset += c;
                }

                uint transCount = sec.aabbAndBase.w;
                if (transCount > 0u) {
                    uint slot = atomicAdd(translucentDrawCount, 1u);
                    if (slot < maxTranslucentDraws) {
                        transCmds[slot].indexCount = transCount * 6u;
                        transCmds[slot].instanceCount = 1u;
                        transCmds[slot].firstIndex = 0u;
                        transCmds[slot].vertexOffset = 0;
                        transCmds[slot].firstInstance = slot;

                        transMetas[slot].sectionIndex = idx;
                        transMetas[slot].quadOffset = runningOffset;
                        transMetas[slot].faceDirAndFlags = 6u;
                        transMetas[slot].lodScale = lodScale;
                        emittedAny = 1u;
                        sectionQuads += transCount;
                    }
                }

                if (emittedAny != 0u) {
                    atomicAdd(visibleSections, 1u);
                    atomicAdd(visibleQuads, sectionQuads);
                }
            }
            """;

    /**
     * Vertex-Pulling LOD shader (zero vertex buffers):
     * Reads 8-byte PackedQuad from QuadArenaSSBO using {@code gl_BaseInstance} and {@code gl_VertexIndex >> 2}.
     * Emits exact Infinite Reverse-Z coordinates matching RenderPearl's clockwise winding.
     */
    public static final String LOD_VERTEX_GLSL = """
            #version 460
            #extension GL_ARB_shader_draw_parameters : enable

            struct GpuSectionHeader {
                ivec4 originAndLod;
                uvec4 aabbAndBase;
                uvec4 opaqueCounts0;
                uvec4 opaqueCounts1;
            };

            struct GpuDrawMeta {
                uint sectionIndex;
                uint quadOffset;
                uint faceDirAndFlags;
                uint lodScale;
            };

            layout(std430, set = 0, binding = 0) readonly buffer QuadArenaSSBO {
                uvec2 quads[];
            };

            layout(std430, set = 0, binding = 1) readonly buffer SectionTableSSBO {
                GpuSectionHeader sections[];
            };

            layout(std430, set = 0, binding = 2) readonly buffer MaterialPaletteSSBO {
                uvec4 materials[];
            };

            layout(std430, set = 0, binding = 4) readonly buffer ActiveMetaSSBO {
                GpuDrawMeta drawMetas[];
            };

            layout(std140, set = 0, binding = 8) uniform FrameUniformUBO {
                mat4 viewProjInfReverseZ;
                vec4 frustumPlanes[6];
                ivec4 camOriginAndCount;
                vec4 camFracAndNear;
                vec4 vanillaRangeAndLodDist;
                vec4 fogColor;
                vec4 fogParams;
                vec4 lightingAndSplit;
            };

            layout(location = 0) out vec4 vColor;
            layout(location = 1) out vec3 vRelPos;
            layout(location = 2) out vec3 vWorldBlockPos;
            layout(location = 3) out float vViewZ;
            layout(location = 4) flat out uint vFlags;

            vec4 unpackRgba(uint c) {
                return vec4(
                    float(c & 255u),
                    float((c >> 8u) & 255u),
                    float((c >> 16u) & 255u),
                    float((c >> 24u) & 255u)
                ) * (1.0 / 255.0);
            }

            void main() {
                GpuDrawMeta meta = drawMetas[gl_BaseInstance];
                GpuSectionHeader sec = sections[meta.sectionIndex];

                uint quadIdx = meta.quadOffset + (uint(gl_VertexIndex) >> 2u);
                uint corner = uint(gl_VertexIndex) & 3u;
                uvec2 packed = quads[quadIdx];

                uint lx = packed.x & 31u;
                uint ly = (packed.x >> 5u) & 31u;
                uint lz = (packed.x >> 10u) & 31u;
                float w = float(((packed.x >> 15u) & 31u) + 1u);
                float h = float(((packed.x >> 20u) & 31u) + 1u);
                uint faceDir = (packed.x >> 25u) & 7u;
                float skyLight = float((packed.x >> 28u) & 15u) * (1.0 / 15.0);
                float blkLight = float(packed.y & 15u) * (1.0 / 15.0);
                uint matId = (packed.y >> 4u) & 0xFFFFFu;

                float cu = float(corner & 1u);
                float cv = float((corner >> 1u) & 1u);
                vec3 localPos = vec3(float(lx), float(ly), float(lz));

                if (faceDir == 0u) {
                    localPos += vec3(cv * w, 1.0, cu * h);
                } else if (faceDir == 1u) {
                    localPos += vec3(cu * w, 0.0, cv * h);
                } else if (faceDir == 2u) {
                    localPos += vec3(cu * w, cv * h, 1.0);
                } else if (faceDir == 3u) {
                    localPos += vec3(cv * w, cu * h, 0.0);
                } else if (faceDir == 4u) {
                    localPos += vec3(1.0, cu * h, cv * w);
                } else {
                    localPos += vec3(0.0, cv * h, cu * w);
                }

                float scale = float(meta.lodScale);
                vec3 relOrigin = vec3(sec.originAndLod.xyz - camOriginAndCount.xyz) - camFracAndNear.xyz;
                vec3 relPos = relOrigin + localPos * scale;
                vec4 clipPos = viewProjInfReverseZ * vec4(relPos, 1.0);
                gl_Position = clipPos;

                uvec4 mat = materials[matId];
                uint packedColor = (faceDir == 0u) ? mat.x : ((faceDir == 1u) ? mat.z : mat.y);
                vec4 albedo = unpackRgba(packedColor);

                float dirShade = (faceDir == 0u) ? 1.0
                        : ((faceDir == 1u) ? 0.5
                        : ((faceDir <= 3u) ? 0.8 : 0.6));

                float skyTerm = skyLight * lightingAndSplit.x;
                float light = max(max(skyTerm, blkLight), lightingAndSplit.y);
                if ((mat.w & 16u) != 0u) {
                    light = 1.0;
                }

                vColor = vec4(albedo.rgb * (dirShade * light), albedo.a);
                vRelPos = relPos;
                vWorldBlockPos = vec3(sec.originAndLod.xyz) + localPos * scale;
                vViewZ = clipPos.w;
                vFlags = mat.w | (faceDir << 16u);
            }
            """;

    /**
     * Translucent variant of the vertex shader reading {@code TranslucentMetaSSBO} (binding 6).
     */
    public static final String LOD_TRANSLUCENT_VERTEX_GLSL =
            LOD_VERTEX_GLSL.replace("binding = 4) readonly buffer ActiveMetaSSBO", "binding = 6) readonly buffer ActiveMetaSSBO");

    /**
     * Fragment shader with exact MC 26.3 Reverse-Z vanilla depth occlusion comparison, smooth
     * interleaved-gradient-noise near/far cross-fade, subtle voxel micro-grain, and MC 26.3 fog.
     */
    public static final String LOD_FRAGMENT_GLSL = """
            #version 460

            layout(set = 1, binding = 0) uniform sampler2D vanillaDepthTex;

            layout(std140, set = 0, binding = 8) uniform FrameUniformUBO {
                mat4 viewProjInfReverseZ;
                vec4 frustumPlanes[6];
                ivec4 camOriginAndCount;
                vec4 camFracAndNear;
                vec4 vanillaRangeAndLodDist;
                vec4 fogColor;
                vec4 fogParams;
                vec4 lightingAndSplit;
            };

            layout(location = 0) in vec4 vColor;
            layout(location = 1) in vec3 vRelPos;
            layout(location = 2) in vec3 vWorldBlockPos;
            layout(location = 3) in float vViewZ;
            layout(location = 4) flat in uint vFlags;

            layout(location = 0) out vec4 outColor;

            float interleavedGradientNoise(vec2 pixel) {
                return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715))));
            }

            float blockGrain(ivec3 p) {
                uint h = uint(p.x) * 374761393u + uint(p.y) * 668265263u + uint(p.z) * 2147483647u;
                h = (h ^ (h >> 13u)) * 1274126177u;
                h = h ^ (h >> 16u);
                return float(h & 255u) * (1.0 / 255.0);
            }

            void main() {
                float vanillaDepth = texelFetch(vanillaDepthTex, ivec2(gl_FragCoord.xy), 0).r;
                if (vanillaDepth > 0.0) {
                    float zNear = camFracAndNear.w;
                    float zFar = vanillaRangeAndLodDist.x;
                    float vanillaViewZ = (zNear * zFar) / (vanillaDepth * (zFar - zNear) + zNear);
                    if (vanillaViewZ <= vViewZ + 1.25) {
                        discard;
                    }
                }

                float horizDist = length(vRelPos.xz);
                float fadeStart = vanillaRangeAndLodDist.y;
                float fadeEnd = vanillaRangeAndLodDist.z;
                if (fadeEnd > fadeStart && horizDist < fadeEnd) {
                    if (horizDist <= fadeStart) {
                        discard;
                    }
                    float t = (horizDist - fadeStart) / max(fadeEnd - fadeStart, 0.001);
                    if (interleavedGradientNoise(gl_FragCoord.xy) > t) {
                        discard;
                    }
                }

                float grainWeight = clamp(1.0 - horizDist / 640.0, 0.0, 1.0) * 0.055;
                float grain = (blockGrain(ivec3(floor(vWorldBlockPos - 0.001))) - 0.5) * 2.0;
                vec3 rgb = clamp(vColor.rgb * (1.0 + grain * grainWeight), 0.0, 1.0);

                float maxLodDist = vanillaRangeAndLodDist.w;
                float lodFogStart = max(fogParams.x, maxLodDist * 0.55);
                float lodFogEnd = max(maxLodDist * 0.98, lodFogStart + 64.0);
                float fogFactor = smoothstep(lodFogStart, lodFogEnd, horizDist);
                if (fogParams.y < 128.0 && fogParams.y > fogParams.x) {
                    float envFog = clamp((length(vRelPos) - fogParams.x) / (fogParams.y - fogParams.x), 0.0, 1.0);
                    fogFactor = max(fogFactor, envFog);
                }
                rgb = mix(rgb, fogColor.rgb, fogFactor * fogColor.a);

                outColor = vec4(rgb, vColor.a);
            }
            """;
}
