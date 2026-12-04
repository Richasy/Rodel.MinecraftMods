package io.github.richasy.seemore.fabric.vulkan;

import com.mojang.renderpearl.backend.vulkan.VulkanFeatureSets;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import com.mojang.renderpearl.backend.vulkan.init.VulkanFeature;
import com.mojang.renderpearl.backend.vulkan.init.VulkanPNextStruct;
import org.lwjgl.vulkan.EXTMeshShader;
import org.lwjgl.vulkan.VkPhysicalDeviceMeshShaderFeaturesEXT;

import java.util.List;
import java.util.Set;

/**
 * Optional Vulkan 1.2+ feature sets requested by SeeMore during RenderPearl device creation.
 *
 * <p>Because every entry is registered through {@code VulkanFeatureSets.optionalFeatureSets()},
 * devices without an optional capability (such as older GPUs without {@code VK_EXT_mesh_shader})
 * continue booting cleanly and fall back to SeeMore's universal Compute + MDI path.
 */
public final class SeeMoreVulkanFeatureSets {
    public static final VulkanPNextStruct MESH_SHADER_FEATURES_STRUCT =
            new VulkanPNextStruct(VkPhysicalDeviceMeshShaderFeaturesEXT.class);

    public static final FeatureSet DRAW_INDIRECT_COUNT = new FeatureSet(
            "SeeMore DrawIndirectCount",
            Set.of(),
            Set.of(new VulkanFeature(VulkanFeatureSets.VK12_FEATURES_STRUCT, "drawIndirectCount")));

    public static final FeatureSet SAMPLER_FILTER_MINMAX = new FeatureSet(
            "SeeMore SamplerFilterMinmax",
            Set.of(),
            Set.of(new VulkanFeature(VulkanFeatureSets.VK12_FEATURES_STRUCT, "samplerFilterMinmax")));

    public static final FeatureSet SHADER_INT64 = new FeatureSet(
            "SeeMore ShaderInt64",
            Set.of(),
            Set.of(new VulkanFeature(VulkanFeatureSets.VK10_FEATURES_STRUCT, "shaderInt64")));

    public static final FeatureSet MESH_SHADER = new FeatureSet(
            "SeeMore EXT MeshShader",
            Set.of(EXTMeshShader.VK_EXT_MESH_SHADER_EXTENSION_NAME),
            Set.of(
                    new VulkanFeature(MESH_SHADER_FEATURES_STRUCT, "taskShader"),
                    new VulkanFeature(MESH_SHADER_FEATURES_STRUCT, "meshShader")));

    public static final List<FeatureSet> ALL_OPTIONAL = List.of(
            DRAW_INDIRECT_COUNT,
            SAMPLER_FILTER_MINMAX,
            SHADER_INT64,
            MESH_SHADER);

    private SeeMoreVulkanFeatureSets() {
    }
}
