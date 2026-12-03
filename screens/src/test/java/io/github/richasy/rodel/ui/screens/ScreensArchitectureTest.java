package io.github.richasy.rodel.ui.screens;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Automated ArchUnit guardrails enforcing purity and MVVM separation in {@code :screens}.
 */
final class ScreensArchitectureTest {
    private static JavaClasses screenClasses;

    @BeforeAll
    static void importScreenClasses() {
        screenClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("io.github.richasy.rodel.ui.screens");
    }

    @Test
    void screensMustRemainPureJavaAndTaffyFree() {
        noClasses()
            .should().dependOnClassesThat().resideInAnyPackage(
                "net.minecraft..",
                "net.fabricmc..",
                "com.mojang..",
                "org.lwjgl..",
                "dev.vfyjxf.taffy..",
                "io.github.richasy.rodel.ui.mc.."
            )
            .check(screenClasses);
    }

    @Test
    void presentationModelsMustNotDependOnWidgetsOrLayoutNodes() {
        noClasses()
            .that().haveSimpleNameEndingWith("State")
            .or().haveSimpleNameEndingWith("Action")
            .should().dependOnClassesThat().resideInAnyPackage(
                "io.github.richasy.rodel.ui.core.widget..",
                "io.github.richasy.rodel.ui.core.layout.."
            )
            .check(screenClasses);
    }
}
