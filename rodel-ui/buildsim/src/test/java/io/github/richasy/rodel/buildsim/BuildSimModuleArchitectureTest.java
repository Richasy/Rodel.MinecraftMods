package io.github.richasy.rodel.buildsim;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Enforces dedicated-server isolation: common/server classes in {@code :buildsim/src/main} must
 * never depend on client-only Minecraft classes or {@code :fabric-runtime} client UI classes.
 */
final class BuildSimModuleArchitectureTest {
    @Test
    void commonServerSourceSetMustBeFreeOfClientAndRuntimeUiImports() {
        Path mainClasses = Path.of("build", "classes", "java", "main").normalize();
        assertTrue(Files.isDirectory(mainClasses), "Expected compiled main classes at " + mainClasses);
        JavaClasses classes = new ClassFileImporter().importPath(mainClasses);
        assertFalse(classes.isEmpty());

        noClasses()
            .should().dependOnClassesThat().resideInAnyPackage(
                "net.minecraft.client..",
                "com.mojang.renderpearl..",
                "io.github.richasy.rodel.ui.mc..",
                "io.github.richasy.rodel.buildsim.client.."
            )
            .check(classes);
    }

    @Test
    void commonServerEntrypointAndSessionManagerLoadWithoutClientRuntime() {
        assertTrue(
            io.github.richasy.rodel.buildsim.mc.RodelBuildSimMod.class.getName()
                .equals("io.github.richasy.rodel.buildsim.mc.RodelBuildSimMod")
        );
        assertTrue(
            io.github.richasy.rodel.buildsim.mc.SiteBoxSessionManager.get() != null
        );
    }
}
