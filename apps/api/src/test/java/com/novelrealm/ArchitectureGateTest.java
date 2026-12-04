package com.novelrealm;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import jakarta.persistence.Entity;

import org.junit.jupiter.api.Test;
import org.springframework.data.repository.Repository;
import org.springframework.modulith.NamedInterface;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RestController;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.EvaluationResult;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.library.GeneralCodingRules;

/**
 * The rules of TARGET inside and between the modules that Spring Modulith does not check. {@code -PgateModule=<name>}
 * keeps the violations of one module or platform library.
 */
class ArchitectureGateTest {

    private static final String MODULES = "com.novelrealm.module";
    private static final String PLATFORM = "com.novelrealm.platform";
    private static final String MODULE_ROOT = "com\\.novelrealm\\.module\\.[a-z]+";
    private static final String[] LAYER_FOLDERS = {
        "controller", "service", "repository", "dto", "entity", "model", "application", "persistence", "api", "internal",
    };

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.novelrealm");

    @Test
    void noFieldIsInjected() {
        assertNoViolation(GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION);
    }

    @Test
    void theApiOfAModuleNeverExposesAnEntityOrARepository() {
        assertNoViolation(methods()
                .that().areDeclaredInClassesThat(EXPOSED)
                .and().arePublic()
                .and().areDeclaredInClassesThat().arePublic()
                .should(notExposePersistence())
                .allowEmptyShould(true));
    }

    @Test
    void aPlatformLibraryNeverDependsOnAModule() {
        assertNoViolation(noClasses().that().resideInAPackage(PLATFORM + "..")
                .should().dependOnClassesThat().resideInAPackage(MODULES + ".."));
    }

    @Test
    void aControllerNeverDependsOnARepository() {
        assertNoViolation(noClasses().that().areAnnotatedWith(RestController.class).or().areAnnotatedWith(Controller.class)
                .should().dependOnClassesThat().areAssignableTo(Repository.class));
    }

    @Test
    void theSubFeaturesOfAModuleHaveNoCycle() {
        assertNoViolation(slices().matching(MODULES + ".(*).(*)..").namingSlices("$1.$2").should().beFreeOfCycles());
    }

    @Test
    void noPackageIsALayerFolder() {
        String[] modulePackages = Stream.concat(Stream.of(LAYER_FOLDERS), Stream.of("web"))
                .map(name -> MODULES + ".." + name + "..")
                .toArray(String[]::new);
        String[] platformPackages = Stream.of(LAYER_FOLDERS).map(name -> PLATFORM + ".." + name + "..").toArray(String[]::new);

        assertNoViolation(noClasses().should().resideInAnyPackage(modulePackages)
                .orShould().resideInAnyPackage(platformPackages));
    }

    private static ArchCondition<JavaMethod> notExposePersistence() {
        return new ArchCondition<>("not expose an entity or a Spring Data repository") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                if (method.getModifiers().contains(JavaModifier.SYNTHETIC)) {
                    return;
                }

                Stream.concat(Stream.of(method.getReturnType()), method.getParameterTypes().stream())
                        .map(JavaType::getAllInvolvedRawTypes)
                        .flatMap(Set::stream)
                        .filter(PERSISTENCE::test)
                        .distinct()
                        .forEach(type -> events.add(SimpleConditionEvent.violated(method,
                                "%s exposes %s".formatted(method.getFullName(), type.getName()))));
            }
        };
    }

    /** What other modules may use: a named interface, or the package of a module that is a single flat package. */
    private static final DescribedPredicate<JavaClass> EXPOSED = DescribedPredicate.describe(
            "the API of a module",
            type -> type.getPackage().isAnnotatedWith(NamedInterface.class) || type.getPackageName().matches(MODULE_ROOT));

    private static final DescribedPredicate<JavaClass> PERSISTENCE = DescribedPredicate.describe(
            "an entity or a repository",
            type -> type.isAnnotatedWith(Entity.class) || type.isAssignableTo(Repository.class));

    private static void assertNoViolation(ArchRule rule) {
        EvaluationResult result = rule.evaluate(CLASSES);
        List<String> violations = result.getFailureReport().getDetails().stream()
                .filter(ArchitectureGateTest::concernsTheSelectedModule)
                .toList();

        assertThat(violations).as(rule.getDescription()).isEmpty();
    }

    private static boolean concernsTheSelectedModule(String violation) {
        return ModularityGateTest.selectedModule()
                .map(identifier -> violation.contains("com.novelrealm." + identifier + ".")
                        || violation.contains("Slice " + identifier.substring(identifier.indexOf('.') + 1) + "."))
                .orElse(true);
    }
}
