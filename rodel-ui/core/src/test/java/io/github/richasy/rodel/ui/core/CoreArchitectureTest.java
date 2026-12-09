package io.github.richasy.rodel.ui.core;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Automated ArchUnit guardrails enforcing the structural contracts of {@code :core}.
 */
final class CoreArchitectureTest {
    private static JavaClasses coreClasses;

    @BeforeAll
    static void importCoreClasses() {
        coreClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("io.github.richasy.rodel.ui.core");
    }

    @Test
    void taffyMustStayEncapsulatedInsideLayoutPackage() {
        noClasses()
            .that().resideOutsideOfPackage("..core.layout..")
            .should().dependOnClassesThat().resideInAPackage("dev.vfyjxf.taffy..")
            .check(coreClasses);
    }

    @Test
    void publicCoreApiMustNotExposeTaffyTypes() {
        methods()
            .that().arePublic()
            .should(new ArchCondition<>("not expose dev.vfyjxf.taffy types in signature") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    if (method.getRawReturnType().getPackageName().startsWith("dev.vfyjxf.taffy")) {
                        events.add(SimpleConditionEvent.violated(method, method.getFullName() + " returns Taffy type " + method.getRawReturnType().getName()));
                    }
                    method.getRawParameterTypes().forEach(param -> {
                        if (param.getPackageName().startsWith("dev.vfyjxf.taffy")) {
                            events.add(SimpleConditionEvent.violated(method, method.getFullName() + " accepts Taffy parameter " + param.getName()));
                        }
                    });
                }
            })
            .check(coreClasses);

        fields()
            .that().arePublic()
            .should(new ArchCondition<>("not expose dev.vfyjxf.taffy types") {
                @Override
                public void check(JavaField field, ConditionEvents events) {
                    if (field.getRawType().getPackageName().startsWith("dev.vfyjxf.taffy")) {
                        events.add(SimpleConditionEvent.violated(field, field.getFullName() + " exposes Taffy type"));
                    }
                }
            })
            .allowEmptyShould(true)
            .check(coreClasses);
    }

    @Test
    void coreMustRemainPureJavaFreeOfMinecraftAndFabric() {
        noClasses()
            .should().dependOnClassesThat().resideInAnyPackage(
                "net.minecraft..",
                "net.fabricmc..",
                "com.mojang..",
                "org.lwjgl..",
                "io.github.richasy.rodel.ui.screens..",
                "io.github.richasy.rodel.ui.mc.."
            )
            .check(coreClasses);
    }

    @Test
    void foundationPackagesMustNotDependOnWidgetsOrInspector() {
        noClasses()
            .that().resideInAnyPackage("..core.theme..", "..core.state..", "..core.scene..")
            .should().dependOnClassesThat().resideInAnyPackage("..core.widget..", "..core.inspector..", "..core.layout..")
            .check(coreClasses);
    }

    @Test
    void noTaffyConstructorsExposedPublicly() {
        coreClasses.forEach(cls -> cls.getConstructors().forEach(ctor -> {
            if (ctor.getModifiers().contains(JavaModifier.PUBLIC)) {
                ctor.getRawParameterTypes().forEach(param -> {
                    if (param.getPackageName().startsWith("dev.vfyjxf.taffy")) {
                        throw new AssertionError("Public constructor exposes Taffy type: " + ctor.getFullName());
                    }
                });
            }
        }));
    }
}
