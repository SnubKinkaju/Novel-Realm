package com.novelrealm.module.catalog;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.DeleteMapping;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * The catalogue only ever adds a chapter or an edition: no route, no repository call and no statement of the module
 * removes one, since the copies of the members point at them.
 */
class CatalogAddOnlyGateTest {

    private static final String CATALOG = "com.novelrealm.module.catalog";
    private static final Path SOURCES = Path.of("src/main/java/com/novelrealm/module/catalog");
    private static final Pattern DELETE = Pattern.compile("(?i)\\bDELETE\\s+FROM\\s+(chapters|novel_editions)\\b");
    private static final Set<String> ADD_ONLY_REPOSITORIES = Set.of(CATALOG + ".chapter.ChapterRepository",
            CATALOG + ".edition.EditionRepository", CATALOG + ".edition.EditionChapterRepository");

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(CATALOG);

    @Test
    void noRouteOfTheCatalogueDeletes() {
        methods().that().areDeclaredInClassesThat().resideInAPackage(CATALOG + "..")
                .should().notBeAnnotatedWith(DeleteMapping.class)
                .check(CLASSES);
    }

    @Test
    void noClassOfTheCatalogueAsksTheRepositoryOfTheChaptersOrOfTheEditionsToDelete() {
        noClasses().that().resideInAPackage(CATALOG + "..")
                .should().callMethodWhere(DescribedPredicate.describe("a delete of a chapter or an edition",
                        (JavaMethodCall call) -> ADD_ONLY_REPOSITORIES.contains(call.getTargetOwner().getName())
                                && call.getName().startsWith("delete")))
                .check(CLASSES);
    }

    @Test
    void noStatementOfTheCatalogueDeletesAChapterOrAnEdition() throws IOException {
        List<Path> deleting;

        try (Stream<Path> files = Files.walk(SOURCES)) {
            deleting = files.filter(file -> file.toString().endsWith(".java"))
                    .filter(file -> DELETE.matcher(read(file)).find())
                    .toList();
        }

        assertThat(SOURCES).isDirectory();
        assertThat(deleting).isEmpty();
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException unreadable) {
            throw new IllegalStateException("Cannot read " + file, unreadable);
        }
    }
}
