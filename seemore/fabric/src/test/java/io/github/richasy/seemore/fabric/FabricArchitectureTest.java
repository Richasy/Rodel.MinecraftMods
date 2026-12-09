package io.github.richasy.seemore.fabric;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

final class FabricArchitectureTest {
    @Test
    void fabricModuleNeverUsesOpenGlApis() {
        JavaClasses classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("io.github.richasy.seemore.fabric");

        noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.lwjgl.opengl..",
                        "com.mojang.renderpearl.backend.opengl..")
                .check(classes);
    }
}
