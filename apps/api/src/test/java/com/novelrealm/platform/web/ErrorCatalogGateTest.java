package com.novelrealm.platform.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class ErrorCatalogGateTest {

    private static final Path MODULES = Path.of("src/main/java/com/novelrealm/module");
    private static final Path BUNDLES = Path.of("src/main/resources/i18n");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d+)(?=[},])");

    @Test
    void theCatalogIncludesTheReleasedSelectionCodes() {
        assertThat(ErrorCatalog.codes()).containsKeys("STALE_SELECTION", "CATEGORY_NOT_EMPTY",
                "CATEGORY_SELECTION_REQUIRED", "INVALID_SELECTION");
    }

    @Test
    void bothBundlesOfEveryModuleDescribeExactlyItsCodes() throws IOException {
        try (var modules = Files.list(MODULES)) {
            var owners = new TreeSet<>(modules.filter(Files::isDirectory).map(Path::getFileName)
                    .map(Path::toString).toList());
            owners.add("platform");

            for (String owner : owners) {
                checkBundle(owner, Locale.ENGLISH);
                checkBundle(owner, Locale.FRENCH);
            }

            assertThat(ErrorCatalog.codes().values()).allMatch(code -> owners.contains(owner(code)));
        }
    }

    private static void checkBundle(String owner, Locale locale) throws IOException {
        Properties bundle = bundle(owner, locale);
        List<ErrorKind> codes = ErrorCatalog.codes().values().stream()
                .filter(code -> owner(code).equals(owner)).toList();
        assertThat(bundle.stringPropertyNames()).as("%s / %s", owner, locale)
                .containsExactlyInAnyOrderElementsOf(codes.stream().map(ErrorKind::name).toList());

        for (ErrorKind code : codes) {
            assertThat(code.name()).matches("[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)*");
            assertThat(code.args()).doesNotHaveDuplicates();
            checkTemplate(bundle.getProperty(code.name()), code, locale);
        }
    }

    private static void checkTemplate(String template, ErrorKind code, Locale locale) {
        assertThat(template).as(code.name()).isNotBlank().doesNotContain("'");
        var format = new MessageFormat(template, locale);
        Set<Integer> indices = PLACEHOLDER.matcher(template).results()
                .map(match -> Integer.valueOf(match.group(1))).collect(Collectors.toSet());

        assertThat(format.getFormatsByArgumentIndex()).as(code.name()).hasSize(code.args().size());
        assertThat(indices).as(code.name()).containsExactlyInAnyOrderElementsOf(
                IntStream.range(0, code.args().size()).boxed().toList());
    }

    static String owner(ErrorKind code) {
        String path = code.getClass().getPackageName().substring("com.novelrealm.".length());

        return path.startsWith("platform.") ? "platform" : path.split("\\.", 3)[1];
    }

    static Properties bundle(String owner, Locale locale) throws IOException {
        String name = Locale.FRENCH.equals(locale) ? "messages_fr.properties" : "messages.properties";
        Properties properties = new Properties();

        try (var reader = Files.newBufferedReader(BUNDLES.resolve(owner).resolve(name), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }

        return properties;
    }
}
