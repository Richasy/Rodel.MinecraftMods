package io.github.richasy.seemore.vulkan;

import io.github.richasy.seemore.vulkan.render.SeeMoreVulkanRenderer;
import io.github.richasy.seemore.vulkan.shader.SeeMoreShaders;
import io.github.richasy.seemore.vulkan.shader.ShaderCompiler;
import io.github.richasy.seemore.vulkan.shader.ShaderStage;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SeeMoreShadersTest {
    @Test
    void allProductionLodShadersCompileToValidVulkan12Spirv() {
        try (ShaderCompiler compiler = new ShaderCompiler()) {
            assertSpirv(compiler.compileToSpirv("seemore_cull.comp", SeeMoreShaders.CULL_COMPUTE_GLSL, ShaderStage.COMPUTE));
            assertSpirv(compiler.compileToSpirv("seemore_hiz_init.comp", SeeMoreShaders.HIZ_INIT_COMPUTE_GLSL, ShaderStage.COMPUTE));
            assertSpirv(compiler.compileToSpirv(
                    "seemore_hiz_down.comp", SeeMoreShaders.HIZ_DOWNSAMPLE_COMPUTE_GLSL, ShaderStage.COMPUTE));
            assertSpirv(compiler.compileToSpirv("seemore_lod.vert", SeeMoreShaders.LOD_VERTEX_GLSL, ShaderStage.VERTEX));
            assertSpirv(compiler.compileToSpirv(
                    "seemore_lod_trans.vert", SeeMoreShaders.LOD_TRANSLUCENT_VERTEX_GLSL, ShaderStage.VERTEX));
            assertSpirv(compiler.compileToSpirv("seemore_lod.mesh", SeeMoreShaders.LOD_MESH_GLSL, ShaderStage.MESH));
            assertSpirv(compiler.compileToSpirv(
                    "seemore_lod_trans.mesh", SeeMoreShaders.LOD_TRANSLUCENT_MESH_GLSL, ShaderStage.MESH));
            assertSpirv(compiler.compileToSpirv("seemore_lod.frag", SeeMoreShaders.LOD_FRAGMENT_GLSL, ShaderStage.FRAGMENT));
        }
    }

    @Test
    void infiniteReverseZProjectionMapsNearToOneAndFarTowardZero() {
        Matrix4f proj = new Matrix4f();
        SeeMoreVulkanRenderer.buildInfiniteReverseZPerspective((float) Math.toRadians(70.0), 16f / 9f, 0.05f, proj);

        Vector4f nearPt = new Vector4f(0f, 0f, -0.05f, 1f).mul(proj);
        assertEquals(1.0f, nearPt.z / nearPt.w, 1e-5f);

        Vector4f farPt = new Vector4f(0f, 0f, -10_000f, 1f).mul(proj);
        assertTrue(farPt.z / farPt.w > 0.0f && farPt.z / farPt.w < 1e-4f);

        float[] planes = new float[24];
        SeeMoreVulkanRenderer.extractReverseZFrustumPlanes(proj, planes);
        // Point straight ahead at z = -100 must be inside all 6 frustum planes
        float testZ = -100f;
        for (int i = 0; i < 6; i++) {
            float d = planes[i * 4] * 0f + planes[i * 4 + 1] * 0f + planes[i * 4 + 2] * testZ + planes[i * 4 + 3];
            assertTrue(d >= 0f, "Point (0,0,-100) failed frustum plane " + i + " with d=" + d);
        }
    }

    private static void assertSpirv(byte[] spv) {
        assertTrue(spv.length >= 64);
        assertEquals(0, spv.length % 4);
        assertEquals(ShaderCompiler.SPIRV_MAGIC, ByteBuffer.wrap(spv).order(ByteOrder.LITTLE_ENDIAN).getInt(0));
    }
}
