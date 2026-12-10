package io.github.richasy.rodel.buildsim.core;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Enforces compile-time pure-Java isolation and MVVM boundaries for {@code :buildsim-core}.
 */
final class BuildSimCoreArchitectureTest {
    private static final JavaClasses CLASSES = new ClassFileImporter()
        .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
        .importPackages("io.github.richasy.rodel.buildsim.core");

    @Test
    void buildSimCoreMustRemainPureJavaFreeOfMinecraftFabricAndTaffy() {
        noClasses()
            .should().dependOnClassesThat().resideInAnyPackage(
                "net.minecraft..",
                "com.mojang..",
                "net.fabricmc..",
                "org.lwjgl..",
                "dev.vfyjxf.taffy..",
                "io.github.richasy.rodel.ui.mc.."
            )
            .check(CLASSES);
    }

    @Test
    void presentationModelMustNotDependOnWidgetsOrLayoutNodes() {
        noClasses()
            .that().haveSimpleNameEndingWith("State")
            .should().dependOnClassesThat().resideInAnyPackage(
                "io.github.richasy.rodel.ui.core.widget..",
                "io.github.richasy.rodel.ui.core.layout.."
            )
            .check(CLASSES);
    }
}
