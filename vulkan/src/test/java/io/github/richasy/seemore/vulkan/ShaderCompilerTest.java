package io.github.richasy.seemore.vulkan;

import io.github.richasy.seemore.vulkan.shader.ShaderCompiler;
import io.github.richasy.seemore.vulkan.shader.ShaderStage;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ShaderCompilerTest {
    @Test
    void compilesVulkan12ComputeAndVertexShadersToValidSpirv() {
        String computeSource = """
                #version 460
                layout(local_size_x = 64, local_size_y = 1, local_size_z = 1) in;
                layout(std430, set = 0, binding = 0) buffer DrawCountBuffer {
                    uint count;
                } drawCount;
                void main() {
                    if (gl_GlobalInvocationID.x == 0u) {
                        atomicAdd(drawCount.count, 1u);
                    }
                }
                """;
        String vertexSource = """
                #version 460
                layout(location = 0) out vec3 vColor;
                void main() {
                    gl_Position = vec4(0.0, 0.0, 0.5, 1.0);
                    vColor = vec3(1.0, 0.5, 0.25);
                }
                """;

        try (ShaderCompiler compiler = new ShaderCompiler()) {
            byte[] computeSpv = compiler.compileToSpirv("cull_smoke.comp", computeSource, ShaderStage.COMPUTE);
            byte[] vertexSpv = compiler.compileToSpirv("quad_smoke.vert", vertexSource, ShaderStage.VERTEX);

            assertSpirvValid(computeSpv);
            assertSpirvValid(vertexSpv);
        }
    }

    private static void assertSpirvValid(byte[] spv) {
        assertTrue(spv.length >= 20, "SPIR-V binary too small: " + spv.length);
        assertEquals(0, spv.length % 4, "SPIR-V length must be 4-byte aligned");
        int magic = ByteBuffer.wrap(spv).order(ByteOrder.LITTLE_ENDIAN).getInt(0);
        assertEquals(ShaderCompiler.SPIRV_MAGIC, magic);
    }
}
