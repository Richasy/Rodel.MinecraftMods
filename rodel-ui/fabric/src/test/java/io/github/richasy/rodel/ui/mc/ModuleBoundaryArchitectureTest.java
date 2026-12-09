package io.github.richasy.rodel.ui.mc;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Enforces the hard boundary between the reusable {@code :fabric-runtime} SDK and the optional
 * vanilla-screen overhaul in {@code :fabric}.
 */
final class ModuleBoundaryArchitectureTest {

    @Test
    void fabricRuntimeSdkMustNotDependOnTitleOverhaulOrScreens() {
        Path runtimeClassesDir = Path.of("..", "fabric-runtime", "build", "classes", "java", "main").normalize();
        assertTrue(Files.isDirectory(runtimeClassesDir), "Expected compiled :fabric-runtime classes at " + runtimeClassesDir);

        JavaClasses runtimeClasses = new ClassFileImporter().importPath(runtimeClassesDir);
        assertFalse(runtimeClasses.isEmpty(), ":fabric-runtime class set must not be empty");

        noClasses()
            .should().dependOnClassesThat().resideInAnyPackage(
                "io.github.richasy.rodel.ui.screens..",
                "io.github.richasy.rodel.ui.mc.render.title3d..",
                "io.github.richasy.rodel.ui.mc.render.diorama..",
                "io.github.richasy.rodel.ui.mc.hud.."
            )
            .check(runtimeClasses);

        noClasses()
            .should().dependOnClassesThat(
                JavaClass.Predicates.resideInAPackage("io.github.richasy.rodel.ui.mc..")
                    .and(JavaClass.Predicates.simpleNameContaining("Title"))
            )
            .check(runtimeClasses);

        noClasses()
            .should().dependOnClassesThat().haveSimpleName("StylizedBackdropRenderer")
            .orShould().dependOnClassesThat().haveSimpleName("GuiMixin")
            .orShould().dependOnClassesThat().haveSimpleName("PanoramaMixin")
            .check(runtimeClasses);
    }

    @Test
    void runtimeMixinsMustExcludeVanillaScreenOverhaulHooks() throws Exception {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("rodel_ui_runtime.mixins.json")) {
            assertNotNull(in, "rodel_ui_runtime.mixins.json must be on test classpath");
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(json.contains("GuiRendererMixin"), "Runtime must include GuiRendererMixin for GPU cleanup");
            assertTrue(json.contains("AbstractContainerScreenMixin"), "Runtime must include spatial container hook");
            assertTrue(json.contains("TooltipRenderUtilMixin"), "Runtime must include opt-in tooltip hook");
            assertFalse(json.contains("GuiMixin"), "Runtime SDK must NEVER hook Gui.setScreen");
            assertFalse(json.contains("PanoramaMixin"), "Runtime SDK must NEVER hook vanilla PanoramaRenderer");
            assertFalse(json.contains("TitleScreenMixin"), "Runtime SDK must NEVER hook vanilla TitleScreen");
        }
    }
}
