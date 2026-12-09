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
     * 3. Previous-frame reprojected Reverse-Z Hi-Z occlusion culling (using unified vanilla+LOD pyramid).
     * 4. 6-direction backface bucket culling (+Y/-Y/+Z/-Z/+X/-X).
     * 5. Dual-mode indirect command emission (VkDrawIndexedIndirectCommand OR VkDrawMeshTasksIndirectCommandEXT).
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

            // 20-byte dual-purpose indirect command slot:
            // - MDI mode:        (indexCount, instanceCount, firstIndex, vertexOffset, firstInstance)
            // - MeshShader mode: (groupCountX, groupCountY, groupCountZ, pad0, pad1) with stride = 20
            struct IndirectDrawCmd {
                uint word0;
                uint word1;
                uint word2;
                int  word3;
                uint word4;
            };

            struct GpuDrawMeta {
                uint sectionIndex;
                uint quadOffset;
                uint faceDirAndFlags;  // bits 0..3 = faceDir (0..6), bits 4..31 = quadCount
                uint lodScale;
            };

            layout(std430, set = 0, binding = 1) readonly buffer SectionTableSSBO {
                GpuSectionHeader sections[];
            };

            layout(std430, set = 0, binding = 3) writeonly buffer OpaqueIndirectSSBO {
                IndirectDrawCmd opaqueCmds[];
            };

            layout(std430, set = 0, binding = 4) writeonly buffer OpaqueMetaSSBO {
                GpuDrawMeta opaqueMetas[];
            };

            layout(std430, set = 0, binding = 5) writeonly buffer TranslucentIndirectSSBO {
                IndirectDrawCmd transCmds[];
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
                uint hizCulledSections;
                uint reserved0;
                uint reserved1;
                uint reserved2;
            };

            layout(std140, set = 0, binding = 8) uniform FrameUniformUBO {
                mat4 viewProjInfReverseZ;
                mat4 prevViewProjInfReverseZ;
                vec4 frustumPlanes[6];
                ivec4 camOriginAndCount;       // xyz = camBlock, w = sectionCapacity
                vec4 camFracAndNear;           // xyz = camFrac, w = zNear
                ivec4 prevCamOriginAndFlags;   // xyz = prevCamBlock, w = bit0:hizActive | bit1:useMeshShader
                vec4 prevCamFracAndHiz;        // xyz = prevCamFrac, w = hizMipCount
                vec4 hizSizeAndVanilla;        // xy = hizSize, zw = viewportSize
                vec4 vanillaRangeAndLodDist;   // x = vanillaFar, y = fadeStart, z = fadeEnd, w = maxLodDist
                vec4 fogColor;
                vec4 fogParams;                // x = envStart, y = envEnd, z = rdStart, w = rdEnd
                vec4 lightingAndSplit;         // x = skyBrightness, y = ambientMin, z = baseSplitDist, w = timeSec
                vec4 vanillaCenterRelCam;      // xy = (vanillaCenterXZ - camXZ) for Freecam-aware near-fade
                vec4 sunDirAndParams;          // xyz = normalized sun dir, w = daylight elevation
            };

            layout(set = 1, binding = 0) uniform sampler2D hizPyramid;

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

            bool isOccludedByPrevHiZ(ivec3 secOrigin, vec3 lMin, vec3 lMax, float scale) {
                vec3 prevRelOrigin = vec3(secOrigin - prevCamOriginAndFlags.xyz) - prevCamFracAndHiz.xyz;
                vec3 pMin = prevRelOrigin + lMin * scale;
                vec3 pMax = prevRelOrigin + lMax * scale;
                float zNearGuard = camFracAndNear.w * 2.5;

                vec2 minUV = vec2(1e9);
                vec2 maxUV = vec2(-1e9);
                float maxNdcZ = 0.0;

                for (int c = 0; c < 8; c++) {
                    vec3 corner = vec3(
                        (c & 1) != 0 ? pMax.x : pMin.x,
                        (c & 2) != 0 ? pMax.y : pMin.y,
                        (c & 4) != 0 ? pMax.z : pMin.z
                    );
                    vec4 clip = prevViewProjInfReverseZ * vec4(corner, 1.0);
                    if (clip.w <= zNearGuard) {
                        return false;
                    }
                    vec3 ndc = clip.xyz / clip.w;
                    vec2 uv = ndc.xy * 0.5 + 0.5;
                    minUV = min(minUV, uv);
                    maxUV = max(maxUV, uv);
                    maxNdcZ = max(maxNdcZ, ndc.z);
                }

                // Conservatively keep any AABB that touched or fell outside previous viewport border
                if (minUV.x < 0.0 || minUV.y < 0.0 || maxUV.x > 1.0 || maxUV.y > 1.0) {
                    return false;
                }

                vec2 sizeTexels = (maxUV - minUV) * hizSizeAndVanilla.xy;
                float maxDim = max(sizeTexels.x, sizeTexels.y);
                int maxMip = max(int(prevCamFracAndHiz.w) - 1, 0);
                // Pick finest mip where the projected AABB fits tightly inside a <= 4x4 texel footprint.
                // Exact texelFetch avoids bleeding adjacent sky (0.0) pixels outside the AABB.
                int mip = clamp(int(ceil(log2(max(maxDim * 0.25, 1.0)))), 0, maxMip);
                ivec2 mipSize = max(ivec2(hizSizeAndVanilla.xy) >> mip, ivec2(1));
                ivec2 minT = clamp(ivec2(floor(minUV * vec2(mipSize))), ivec2(0), mipSize - ivec2(1));
                ivec2 maxT = clamp(ivec2(floor(maxUV * vec2(mipSize))), ivec2(0), mipSize - ivec2(1));
                if ((maxT.x - minT.x) > 3 || (maxT.y - minT.y) > 3) {
                    mip = min(mip + 1, maxMip);
                    mipSize = max(ivec2(hizSizeAndVanilla.xy) >> mip, ivec2(1));
                    minT = clamp(ivec2(floor(minUV * vec2(mipSize))), ivec2(0), mipSize - ivec2(1));
                    maxT = clamp(ivec2(floor(maxUV * vec2(mipSize))), ivec2(0), mipSize - ivec2(1));
                }

                float minOccluderZ = 1.0;
                for (int ty = minT.y; ty <= maxT.y; ty++) {
                    for (int tx = minT.x; tx <= maxT.x; tx++) {
                        minOccluderZ = min(minOccluderZ, texelFetch(hizPyramid, ivec2(tx, ty), mip).r);
                    }
                }

                // Reverse-Z: smaller Z means farther from camera. Relative tolerance is scale-invariant.
                return maxNdcZ < (minOccluderZ * 0.992);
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

                uint frameFlags = uint(prevCamOriginAndFlags.w);
                bool hizActive = (frameFlags & 1u) != 0u;
                bool useMeshShader = (frameFlags & 2u) != 0u;
                if (hizActive && isOccludedByPrevHiZ(sec.originAndLod.xyz, lMin, lMax, float(lodScale))) {
                    atomicAdd(hizCulledSections, 1u);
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
                            if (useMeshShader) {
                                opaqueCmds[slot].word0 = (c + 31u) >> 5u;
                                opaqueCmds[slot].word1 = 1u;
                                opaqueCmds[slot].word2 = 1u;
                                opaqueCmds[slot].word3 = 0;
                                opaqueCmds[slot].word4 = 0u;
                            } else {
                                opaqueCmds[slot].word0 = c * 6u;
                                opaqueCmds[slot].word1 = 1u;
                                opaqueCmds[slot].word2 = 0u;
                                opaqueCmds[slot].word3 = 0;
                                opaqueCmds[slot].word4 = slot;
                            }

                            opaqueMetas[slot].sectionIndex = idx;
                            opaqueMetas[slot].quadOffset = runningOffset;
                            opaqueMetas[slot].faceDirAndFlags = d | (c << 4u);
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
                        if (useMeshShader) {
                            transCmds[slot].word0 = (transCount + 31u) >> 5u;
                            transCmds[slot].word1 = 1u;
                            transCmds[slot].word2 = 1u;
                            transCmds[slot].word3 = 0;
                            transCmds[slot].word4 = 0u;
                        } else {
                            transCmds[slot].word0 = transCount * 6u;
                            transCmds[slot].word1 = 1u;
                            transCmds[slot].word2 = 0u;
                            transCmds[slot].word3 = 0;
                            transCmds[slot].word4 = slot;
                        }

                        transMetas[slot].sectionIndex = idx;
                        transMetas[slot].quadOffset = runningOffset;
                        transMetas[slot].faceDirAndFlags = 6u | (transCount << 4u);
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
                mat4 prevViewProjInfReverseZ;
                vec4 frustumPlanes[6];
                ivec4 camOriginAndCount;
                vec4 camFracAndNear;
                ivec4 prevCamOriginAndFlags;
                vec4 prevCamFracAndHiz;
                vec4 hizSizeAndVanilla;
                vec4 vanillaRangeAndLodDist;
                vec4 fogColor;
                vec4 fogParams;
                vec4 lightingAndSplit;
                vec4 vanillaCenterRelCam;
                vec4 sunDirAndParams;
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

            vec3 faceNormalForDir(uint d) {
                if (d == 0u) return vec3(0.0, 1.0, 0.0);
                if (d == 1u) return vec3(0.0, -1.0, 0.0);
                if (d == 2u) return vec3(0.0, 0.0, 1.0);
                if (d == 3u) return vec3(0.0, 0.0, -1.0);
                if (d == 4u) return vec3(1.0, 0.0, 0.0);
                return vec3(-1.0, 0.0, 0.0);
            }

            vec3 acesTonemap(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }

            vec3 shadeShaderPackVoxel(vec3 albedoSrgb, uint faceDir, uint matFlags, float skyLight, float blkLight) {
                vec3 lin = pow(max(albedoSrgb, vec3(0.0001)), vec3(2.2));
                if ((matFlags & 16u) != 0u) {
                    return pow(acesTonemap(lin * 1.45), vec3(1.0 / 2.2));
                }
                // Soften raw vanilla chroma so distant terrain harmonizes with filmic shaderpacks (Photon/Complementary/Solas).
                float luma = dot(lin, vec3(0.2126, 0.7152, 0.0722));
                lin = mix(vec3(luma), lin, 0.80);
                vec3 n = faceNormalForDir(faceDir);
                vec3 sunDir = sunDirAndParams.xyz;
                float elev = sunDirAndParams.w;
                float skyFactor = skyLight * lightingAndSplit.x;
                float sunVis = smoothstep(0.55, 0.96, skyLight) * smoothstep(0.02, 0.18, elev);
                float ndotl = max(dot(n, sunDir), 0.0);
                vec3 warmSun = mix(vec3(1.18, 0.58, 0.28), vec3(0.96, 0.91, 0.83), smoothstep(0.05, 0.45, elev));
                vec3 skyAmb = mix(vec3(0.09, 0.13, 0.23), vec3(0.30, 0.42, 0.62), smoothstep(0.0, 0.35, elev));
                float hemi = 0.50 + 0.50 * n.y;
                float slopeShade = (faceDir == 0u) ? 1.0 : ((faceDir == 1u) ? 0.65 : 0.86);
                vec3 direct = warmSun * (ndotl * sunVis * 0.76);
                vec3 ambient = skyAmb * (hemi * max(skyFactor, 0.10) * 0.50) + vec3(0.020);
                vec3 torch = vec3(1.35, 0.92, 0.48) * (blkLight * blkLight * 1.20);
                vec3 lit = lin * ((direct + ambient) * slopeShade + torch);
                if ((matFlags & 8u) != 0u) {
                    vec3 waterSky = mix(vec3(0.08, 0.16, 0.28), vec3(0.24, 0.40, 0.60), smoothstep(0.0, 0.4, elev));
                    lit = mix(lit * 0.70, waterSky, 0.52);
                }
                return pow(acesTonemap(lit), vec3(1.0 / 2.2));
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

                vec3 shadedRgb = ((prevCamOriginAndFlags.w & 4) != 0)
                        ? shadeShaderPackVoxel(albedo.rgb, faceDir, mat.w, skyLight, blkLight)
                        : (albedo.rgb * (dirShade * light));
                vColor = vec4(shadedRgb, albedo.a);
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
     * Hardware {@code VK_EXT_mesh_shader} LOD accelerator (32 quads / 128 vertices / 64 triangles per warp).
     * Eliminates static index buffer fetches and vertex input assembly entirely on RTX / RDNA2+ / Arc+ GPUs.
     */
    public static final String LOD_MESH_GLSL = """
            #version 460
            #extension GL_EXT_mesh_shader : require
            #extension GL_ARB_shader_draw_parameters : enable

            layout(local_size_x = 32, local_size_y = 1, local_size_z = 1) in;
            layout(triangles, max_vertices = 128, max_primitives = 64) out;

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
                mat4 prevViewProjInfReverseZ;
                vec4 frustumPlanes[6];
                ivec4 camOriginAndCount;
                vec4 camFracAndNear;
                ivec4 prevCamOriginAndFlags;
                vec4 prevCamFracAndHiz;
                vec4 hizSizeAndVanilla;
                vec4 vanillaRangeAndLodDist;
                vec4 fogColor;
                vec4 fogParams;
                vec4 lightingAndSplit;
                vec4 vanillaCenterRelCam;
                vec4 sunDirAndParams;
            };

            layout(location = 0) out vec4 vColor[];
            layout(location = 1) out vec3 vRelPos[];
            layout(location = 2) out vec3 vWorldBlockPos[];
            layout(location = 3) out float vViewZ[];
            layout(location = 4) flat out uint vFlags[];

            vec4 unpackRgba(uint c) {
                return vec4(
                    float(c & 255u),
                    float((c >> 8u) & 255u),
                    float((c >> 16u) & 255u),
                    float((c >> 24u) & 255u)
                ) * (1.0 / 255.0);
            }

            vec3 faceNormalForDir(uint d) {
                if (d == 0u) return vec3(0.0, 1.0, 0.0);
                if (d == 1u) return vec3(0.0, -1.0, 0.0);
                if (d == 2u) return vec3(0.0, 0.0, 1.0);
                if (d == 3u) return vec3(0.0, 0.0, -1.0);
                if (d == 4u) return vec3(1.0, 0.0, 0.0);
                return vec3(-1.0, 0.0, 0.0);
            }

            vec3 acesTonemap(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }

            vec3 shadeShaderPackVoxel(vec3 albedoSrgb, uint faceDir, uint matFlags, float skyLight, float blkLight) {
                vec3 lin = pow(max(albedoSrgb, vec3(0.0001)), vec3(2.2));
                if ((matFlags & 16u) != 0u) {
                    return pow(acesTonemap(lin * 1.45), vec3(1.0 / 2.2));
                }
                // Soften raw vanilla chroma so distant terrain harmonizes with filmic shaderpacks (Photon/Complementary/Solas).
                float luma = dot(lin, vec3(0.2126, 0.7152, 0.0722));
                lin = mix(vec3(luma), lin, 0.80);
                vec3 n = faceNormalForDir(faceDir);
                vec3 sunDir = sunDirAndParams.xyz;
                float elev = sunDirAndParams.w;
                float skyFactor = skyLight * lightingAndSplit.x;
                float sunVis = smoothstep(0.55, 0.96, skyLight) * smoothstep(0.02, 0.18, elev);
                float ndotl = max(dot(n, sunDir), 0.0);
                vec3 warmSun = mix(vec3(1.18, 0.58, 0.28), vec3(0.96, 0.91, 0.83), smoothstep(0.05, 0.45, elev));
                vec3 skyAmb = mix(vec3(0.09, 0.13, 0.23), vec3(0.30, 0.42, 0.62), smoothstep(0.0, 0.35, elev));
                float hemi = 0.50 + 0.50 * n.y;
                float slopeShade = (faceDir == 0u) ? 1.0 : ((faceDir == 1u) ? 0.65 : 0.86);
                vec3 direct = warmSun * (ndotl * sunVis * 0.76);
                vec3 ambient = skyAmb * (hemi * max(skyFactor, 0.10) * 0.50) + vec3(0.020);
                vec3 torch = vec3(1.35, 0.92, 0.48) * (blkLight * blkLight * 1.20);
                vec3 lit = lin * ((direct + ambient) * slopeShade + torch);
                if ((matFlags & 8u) != 0u) {
                    vec3 waterSky = mix(vec3(0.08, 0.16, 0.28), vec3(0.24, 0.40, 0.60), smoothstep(0.0, 0.4, elev));
                    lit = mix(lit * 0.70, waterSky, 0.52);
                }
                return pow(acesTonemap(lit), vec3(1.0 / 2.2));
            }

            void main() {
                GpuDrawMeta meta = drawMetas[gl_DrawID];
                uint totalQuads = meta.faceDirAndFlags >> 4u;
                uint groupBase = gl_WorkGroupID.x * 32u;
                uint quadCountInGroup = (groupBase < totalQuads) ? min(32u, totalQuads - groupBase) : 0u;

                SetMeshOutputsEXT(quadCountInGroup * 4u, quadCountInGroup * 2u);

                uint tid = gl_LocalInvocationID.x;
                if (tid >= quadCountInGroup) {
                    return;
                }

                GpuSectionHeader sec = sections[meta.sectionIndex];
                uvec2 packed = quads[meta.quadOffset + groupBase + tid];

                uint lx = packed.x & 31u;
                uint ly = (packed.x >> 5u) & 31u;
                uint lz = (packed.x >> 10u) & 31u;
                float w = float(((packed.x >> 15u) & 31u) + 1u);
                float h = float(((packed.x >> 20u) & 31u) + 1u);
                uint faceDir = (packed.x >> 25u) & 7u;
                float skyLight = float((packed.x >> 28u) & 15u) * (1.0 / 15.0);
                float blkLight = float(packed.y & 15u) * (1.0 / 15.0);
                uint matId = (packed.y >> 4u) & 0xFFFFFu;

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
                vec3 shadedRgb = ((prevCamOriginAndFlags.w & 4) != 0)
                        ? shadeShaderPackVoxel(albedo.rgb, faceDir, mat.w, skyLight, blkLight)
                        : (albedo.rgb * (dirShade * light));
                vec4 outCol = vec4(shadedRgb, albedo.a);
                uint outFlag = mat.w | (faceDir << 16u);

                float scale = float(meta.lodScale);
                vec3 relOrigin = vec3(sec.originAndLod.xyz - camOriginAndCount.xyz) - camFracAndNear.xyz;
                vec3 secOriginF = vec3(sec.originAndLod.xyz);
                vec3 baseLocal = vec3(float(lx), float(ly), float(lz));
                uint vBase = tid * 4u;

                for (uint corner = 0u; corner < 4u; corner++) {
                    float cu = float(corner & 1u);
                    float cv = float((corner >> 1u) & 1u);
                    vec3 localPos = baseLocal;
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

                    vec3 relPos = relOrigin + localPos * scale;
                    vec4 clipPos = viewProjInfReverseZ * vec4(relPos, 1.0);
                    uint vIdx = vBase + corner;
                    gl_MeshVerticesEXT[vIdx].gl_Position = clipPos;
                    vColor[vIdx] = outCol;
                    vRelPos[vIdx] = relPos;
                    vWorldBlockPos[vIdx] = secOriginF + localPos * scale;
                    vViewZ[vIdx] = clipPos.w;
                    vFlags[vIdx] = outFlag;
                }

                uint pBase = tid * 2u;
                gl_PrimitiveTriangleIndicesEXT[pBase] = uvec3(vBase, vBase + 1u, vBase + 2u);
                gl_PrimitiveTriangleIndicesEXT[pBase + 1u] = uvec3(vBase + 2u, vBase + 1u, vBase + 3u);
            }
            """;

    /**
     * Translucent variant of the {@code VK_EXT_mesh_shader} reading {@code TranslucentMetaSSBO} (binding 6).
     */
    public static final String LOD_TRANSLUCENT_MESH_GLSL =
            LOD_MESH_GLSL.replace("binding = 4) readonly buffer ActiveMetaSSBO", "binding = 6) readonly buffer ActiveMetaSSBO");

    /**
     * Reverse-Z Hi-Z Mip-0 builder fusing Minecraft's vanilla {@code MainTarget} depth and SeeMore's
     * opaque {@code LodDepth} into a unified conservative {@code R32_SFLOAT} min-depth pyramid.
     */
    public static final String HIZ_INIT_COMPUTE_GLSL = """
            #version 460
            layout(local_size_x = 8, local_size_y = 8, local_size_z = 1) in;

            layout(set = 0, binding = 0) uniform sampler2D vanillaDepthTex;
            layout(set = 0, binding = 1) uniform sampler2D lodDepthTex;
            layout(r32f, set = 0, binding = 2) writeonly uniform image2D dstMip0;

            layout(push_constant) uniform HizInitPush {
                ivec2 srcSize;
                ivec2 dstSize;
                float zNear;
                float zFar;
                float lodZNear;
                float lodZFar;
            } pc;

            void main() {
                ivec2 gid = ivec2(gl_GlobalInvocationID.xy);
                if (gid.x >= pc.dstSize.x || gid.y >= pc.dstSize.y) {
                    return;
                }
                int x0 = int(floor(float(gid.x) * float(pc.srcSize.x) / float(pc.dstSize.x)));
                int x1 = min(pc.srcSize.x, max(x0 + 1, int(ceil(float(gid.x + 1) * float(pc.srcSize.x) / float(pc.dstSize.x)))));
                int y0 = int(floor(float(gid.y) * float(pc.srcSize.y) / float(pc.dstSize.y)));
                int y1 = min(pc.srcSize.y, max(y0 + 1, int(ceil(float(gid.y + 1) * float(pc.srcSize.y) / float(pc.dstSize.y)))));

                float minCombinedZ = 1.0;
                for (int py = y0; py < y1; py++) {
                    for (int px = x0; px < x1; px++) {
                        float vDepth = texelFetch(vanillaDepthTex, ivec2(px, py), 0).r;
                        float vInfZ = 0.0;
                        if (vDepth > 0.0) {
                            float vViewZ = (pc.zNear * pc.zFar) / (vDepth * (pc.zFar - pc.zNear) + pc.zNear);
                            vInfZ = pc.zNear / max(vViewZ, pc.zNear);
                        }
                        float lDepth = texelFetch(lodDepthTex, ivec2(px, py), 0).r;
                        float lInfZ = lDepth;
                        if (pc.lodZNear > 0.0) {
                            lInfZ = 0.0;
                            if (lDepth > 0.0) {
                                float lViewZ = (pc.lodZNear * pc.lodZFar)
                                        / (lDepth * (pc.lodZFar - pc.lodZNear) + pc.lodZNear);
                                lInfZ = pc.zNear / max(lViewZ, pc.zNear);
                            }
                        }
                        float closestPixelZ = max(vInfZ, lInfZ);
                        minCombinedZ = min(minCombinedZ, closestPixelZ);
                    }
                }
                imageStore(dstMip0, gid, vec4(minCombinedZ, 0.0, 0.0, 0.0));
            }
            """;

    /**
     * Conservative 2x2 Reverse-Z Hi-Z mip-chain reduction ({@code min} = farthest occluder in tile).
     */
    public static final String HIZ_DOWNSAMPLE_COMPUTE_GLSL = """
            #version 460
            layout(local_size_x = 8, local_size_y = 8, local_size_z = 1) in;

            layout(r32f, set = 0, binding = 0) readonly uniform image2D srcMip;
            layout(r32f, set = 0, binding = 1) writeonly uniform image2D dstMip;

            layout(push_constant) uniform HizDownPush {
                ivec2 srcSize;
                ivec2 dstSize;
            } pc;

            void main() {
                ivec2 gid = ivec2(gl_GlobalInvocationID.xy);
                if (gid.x >= pc.dstSize.x || gid.y >= pc.dstSize.y) {
                    return;
                }
                ivec2 base = gid * 2;
                ivec2 p00 = min(base, pc.srcSize - ivec2(1));
                ivec2 p10 = min(base + ivec2(1, 0), pc.srcSize - ivec2(1));
                ivec2 p01 = min(base + ivec2(0, 1), pc.srcSize - ivec2(1));
                ivec2 p11 = min(base + ivec2(1, 1), pc.srcSize - ivec2(1));

                float d00 = imageLoad(srcMip, p00).r;
                float d10 = imageLoad(srcMip, p10).r;
                float d01 = imageLoad(srcMip, p01).r;
                float d11 = imageLoad(srcMip, p11).r;
                float reduced = min(min(d00, d10), min(d01, d11));
                imageStore(dstMip, gid, vec4(reduced, 0.0, 0.0, 0.0));
            }
            """;

    /**
     * Fragment shader with exact MC 26.3 Reverse-Z vanilla depth occlusion comparison, smooth
     * interleaved-gradient-noise near/far cross-fade, subtle voxel micro-grain, and MC 26.3 fog.
     */
    public static final String LOD_FRAGMENT_GLSL = """
            #version 460

            layout(set = 1, binding = 0) uniform sampler2D vanillaDepthTex;

            layout(std140, set = 0, binding = 8) uniform FrameUniformUBO {
                mat4 viewProjInfReverseZ;
                mat4 prevViewProjInfReverseZ;
                vec4 frustumPlanes[6];
                ivec4 camOriginAndCount;
                vec4 camFracAndNear;
                ivec4 prevCamOriginAndFlags;
                vec4 prevCamFracAndHiz;
                vec4 hizSizeAndVanilla;
                vec4 vanillaRangeAndLodDist;
                vec4 fogColor;
                vec4 fogParams;
                vec4 lightingAndSplit;
                vec4 vanillaCenterRelCam;
                vec4 sunDirAndParams;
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
                // Anchor vanilla near-fade circle to the server chunk-loading center (player XZ),
                // so detached Freecam cameras never punch an empty hole through distant cached LODs.
                float vanillaCenterDist = length(vRelPos.xz - vanillaCenterRelCam.xy);
                float fadeStart = vanillaRangeAndLodDist.y;
                float fadeEnd = vanillaRangeAndLodDist.z;
                if (fadeEnd > fadeStart && vanillaCenterDist < fadeEnd) {
                    if (vanillaCenterDist <= fadeStart) {
                        discard;
                    }
                    float t = (vanillaCenterDist - fadeStart) / max(fadeEnd - fadeStart, 0.001);
                    if (interleavedGradientNoise(gl_FragCoord.xy) > t) {
                        discard;
                    }
                }

                float grainWeight = clamp(1.0 - horizDist / 640.0, 0.0, 1.0) * 0.055;
                float grain = (blockGrain(ivec3(floor(vWorldBlockPos - 0.001))) - 0.5) * 2.0;
                vec3 rgb = clamp(vColor.rgb * (1.0 + grain * grainWeight), 0.0, 1.0);

                float maxLodDist = vanillaRangeAndLodDist.w;
                if ((prevCamOriginAndFlags.w & 4) != 0) {
                    // Shaderpack mode: exponential Rayleigh/Mie aerial perspective + smooth alpha melt into Iris sky.
                    float distBeyond = max(horizDist - fadeStart, 0.0);
                    float aerial = 1.0 - exp(-distBeyond * 0.00072);
                    float elevTint = clamp(sunDirAndParams.w * 2.5, 0.15, 1.0);
                    vec3 dayMist = mix(vec3(0.46, 0.59, 0.76), vec3(0.64, 0.73, 0.84), clamp(vRelPos.y * 0.0018 + 0.45, 0.0, 1.0));
                    vec3 aerialTint = mix(fogColor.rgb * 0.55, dayMist, elevTint);
                    rgb = mix(rgb, aerialTint, aerial * 0.58);
                    float skyFadeStart = max(fogParams.x, maxLodDist * 0.52);
                    float skyFadeEnd = max(maxLodDist * 0.97, skyFadeStart + 96.0);
                    float skyFade = smoothstep(skyFadeStart, skyFadeEnd, horizDist);
                    if (fogParams.y < 128.0 && fogParams.y > fogParams.x) {
                        float envFog = clamp((length(vRelPos) - fogParams.x) / (fogParams.y - fogParams.x), 0.0, 1.0);
                        skyFade = max(skyFade, envFog);
                    }
                    outColor = vec4(rgb, vColor.a * (1.0 - skyFade));
                } else {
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
            }
            """;
}
