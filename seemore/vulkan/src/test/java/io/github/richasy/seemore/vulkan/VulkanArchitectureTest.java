package io.github.richasy.seemore.vulkan;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

final class VulkanArchitectureTest {
    @Test
    void vulkanModuleHasZeroMinecraftOrFabricDependencies() {
        JavaClasses classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("io.github.richasy.seemore.vulkan");

        noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("net.minecraft..", "com.mojang..", "net.fabricmc..")
                .check(classes);
    }
}
