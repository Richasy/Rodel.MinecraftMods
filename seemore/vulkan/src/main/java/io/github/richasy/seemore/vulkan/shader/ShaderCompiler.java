package io.github.richasy.seemore.vulkan.shader;

import org.lwjgl.util.shaderc.Shaderc;

import java.nio.ByteBuffer;

/**
 * Deterministic GLSL 460 -> SPIR-V 1.5 (Vulkan 1.2) compiler backed by LWJGL ShaderC.
 */
public final class ShaderCompiler implements AutoCloseable {
    public static final int SPIRV_MAGIC = 0x0723_0203;

    private final long compiler;
    private final long baseOptions;
    private boolean closed;

    public ShaderCompiler() {
        this.compiler = Shaderc.shaderc_compiler_initialize();
        if (this.compiler == 0L) {
            throw new IllegalStateException("Failed to initialize ShaderC compiler");
        }
        this.baseOptions = Shaderc.shaderc_compile_options_initialize();
        if (this.baseOptions == 0L) {
            Shaderc.shaderc_compiler_release(this.compiler);
            throw new IllegalStateException("Failed to initialize ShaderC compile options");
        }
        Shaderc.shaderc_compile_options_set_target_env(
                baseOptions, Shaderc.shaderc_target_env_vulkan, Shaderc.shaderc_env_version_vulkan_1_2);
        Shaderc.shaderc_compile_options_set_target_spirv(baseOptions, Shaderc.shaderc_spirv_version_1_5);
        Shaderc.shaderc_compile_options_set_optimization_level(
                baseOptions, Shaderc.shaderc_optimization_level_performance);
    }

    /**
     * Compiles GLSL source text to a freshly copied SPIR-V binary array.
     */
    public byte[] compileToSpirv(String sourceName, String glslSource, ShaderStage stage) {
        if (closed) {
            throw new IllegalStateException("ShaderCompiler has already been closed");
        }
        long result = Shaderc.shaderc_compile_into_spv(
                compiler, glslSource, stage.shadercKind(), sourceName, "main", baseOptions);
        if (result == 0L) {
            throw new IllegalStateException("ShaderC returned null result for " + sourceName);
        }
        try {
            int status = Shaderc.shaderc_result_get_compilation_status(result);
            if (status != Shaderc.shaderc_compilation_status_success) {
                String error = Shaderc.shaderc_result_get_error_message(result);
                throw new IllegalArgumentException(
                        "SPIR-V compilation failed for " + sourceName + " (status " + status + "): " + error);
            }
            ByteBuffer bytes = Shaderc.shaderc_result_get_bytes(result);
            if (bytes == null || bytes.remaining() < 4) {
                throw new IllegalStateException("Empty SPIR-V output for " + sourceName);
            }
            byte[] copy = new byte[bytes.remaining()];
            bytes.get(copy);
            return copy;
        } finally {
            Shaderc.shaderc_result_release(result);
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        Shaderc.shaderc_compile_options_release(baseOptions);
        Shaderc.shaderc_compiler_release(compiler);
    }
}
