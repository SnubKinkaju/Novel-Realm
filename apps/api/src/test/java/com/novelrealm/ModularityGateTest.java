package com.novelrealm;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/**
 * The modules of the API, read by Spring Modulith from their {@code @ApplicationModule} package: each one reaches
 * another only through its root package or a named interface, among the dependencies it declares, and never in a
 * cycle. {@code -PgateModule=<module>} lists the violations of one module or library.
 */
class ModularityGateTest {

    private static final ApplicationModules MODULES = ApplicationModules.of(ApiApplication.class);

    @Test
    void theModulesRespectTheirBoundaries() {
        List<String> violations = MODULES.detectViolations().getMessages().stream()
                .filter(ModularityGateTest::concernsTheSelectedModule)
                .toList();

        assertThat(violations).as("Spring Modulith violations").isEmpty();
    }

    @Test
    void theModuleDocumentationIsWritten() {
        new Documenter(MODULES).writeDocumentation();
    }

    /**
     * The identifier of the module {@code -PgateModule} selects, such as {@code module.review} or {@code platform.web}:
     * a bare name ({@code review}, {@code web}) is resolved against the modules of the application.
     */
    static Optional<String> selectedModule() {
        return Optional.ofNullable(System.getProperty("gate.module"))
                .filter(module -> !module.isBlank())
                .map(ModularityGateTest::identifierOf);
    }

    private static String identifierOf(String name) {
        return MODULES.stream()
                .map(module -> module.getIdentifier().toString())
                .filter(identifier -> identifier.equals(name) || identifier.endsWith("." + name))
                .findFirst()
                .orElse(name);
    }

    // A cycle names every module it goes through; any other violation names its module first.
    private static boolean concernsTheSelectedModule(String message) {
        return selectedModule()
                .map(module -> message.startsWith("Module '" + module + "'")
                        || (message.startsWith("Cycle") && message.contains(" " + module + " ")))
                .orElse(true);
    }
}
