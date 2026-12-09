package io.github.richasy.seemore.vulkan.shader;

import org.lwjgl.util.shaderc.Shaderc;

/**
 * Supported Vulkan shader stages compiled via LWJGL ShaderC into SPIR-V 1.5 (Vulkan 1.2).
 */
public enum ShaderStage {
    VERTEX(Shaderc.shaderc_glsl_vertex_shader),
    FRAGMENT(Shaderc.shaderc_glsl_fragment_shader),
    COMPUTE(Shaderc.shaderc_glsl_compute_shader),
    TASK(Shaderc.shaderc_glsl_task_shader),
    MESH(Shaderc.shaderc_glsl_mesh_shader);

    private final int shadercKind;

    ShaderStage(int shadercKind) {
        this.shadercKind = shadercKind;
    }

    public int shadercKind() {
        return shadercKind;
    }
}
