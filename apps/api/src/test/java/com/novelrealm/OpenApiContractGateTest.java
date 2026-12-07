package com.novelrealm;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.core.util.Separators;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.cfg.JsonNodeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The OpenAPI description the controllers produce is the committed {@code apps/api/openapi.json}, which the clients are
 * generated from: a change of the API shows in that file's diff, for review. {@code mise api:openapi} rewrites the file
 * (the test then writes instead of comparing).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresContainerConfiguration.class)
class OpenApiContractGateTest {

    private static final Path CONTRACT = Path.of("openapi.json");
    private static final String WRITE_PROPERTY = "openapi.write";
    private static final String API_DOCS = "/v3/api-docs";
    private static final String API_PREFIX = "/api/";
    private static final String OPERATION_ID = "[A-Z][A-Za-z]*_[a-z][A-Za-z]*";
    private static final Set<String> HTTP_METHODS = Set.of("get", "put", "post", "delete", "patch", "head", "options");

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(JsonNodeFeature.WRITE_PROPERTIES_SORTED)
            .build();

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void theCommittedContractIsTheOneTheControllersProduce() throws IOException {
        String contract = canonical(describe());

        if (Boolean.getBoolean(WRITE_PROPERTY)) {
            Files.writeString(CONTRACT, contract, StandardCharsets.UTF_8);

            return;
        }

        assertThat(CONTRACT).as("apps/api/openapi.json is missing: `mise api:openapi` writes it").exists();
        assertThat(Files.readString(CONTRACT, StandardCharsets.UTF_8))
                .as("apps/api/openapi.json is not what the controllers produce: `mise api:openapi` rewrites it")
                .isEqualTo(contract);
    }

    @Test
    void everyRouteOfTheControllersIsDescribed() throws IOException {
        Set<String> routes = handlerMapping.getHandlerMethods().keySet().stream()
                .flatMap(OpenApiContractGateTest::routesOf)
                .collect(Collectors.toSet());

        assertThat(routes).isNotEmpty();
        assertThat(describedRoutes(describe())).containsAll(routes);
    }

    @Test
    void operationIdsAreUniqueAndNameTheirController() throws IOException {
        assertThat(operationIds(describe())).doesNotHaveDuplicates().allMatch(id -> id.matches(OPERATION_ID));
    }

    private JsonNode describe() throws IOException {
        String body = mvc.get().uri(API_DOCS).exchange().assertThat().hasStatusOk().actual()
                .getResponse().getContentAsString(StandardCharsets.UTF_8);
        return MAPPER.readTree(body);
    }

    /** Pretty-printed with two spaces and sorted keys, one array element per line, ending with a newline. */
    private static String canonical(JsonNode description) {
        DefaultIndenter indenter = new DefaultIndenter("  ", "\n");
        DefaultPrettyPrinter printer = new DefaultPrettyPrinter()
                .withSeparators(Separators.createDefaultInstance()
                        .withObjectNameValueSpacing(Separators.Spacing.AFTER)
                        .withObjectEmptySeparator("")
                        .withArrayEmptySeparator(""))
                .withObjectIndenter(indenter)
                .withArrayIndenter(indenter);
        return MAPPER.writer().with(printer).writeValueAsString(description) + "\n";
    }

    private static Stream<String> routesOf(RequestMappingInfo mapping) {
        return mapping.getPatternValues().stream()
                .filter(pattern -> pattern.startsWith(API_PREFIX))
                .flatMap(pattern -> mapping.getMethodsCondition().getMethods().stream()
                        .map(method -> method.name() + " " + pattern));
    }

    private static Set<String> describedRoutes(JsonNode description) {
        return operations(description)
                .map(operation -> operation.getKey().toUpperCase(Locale.ROOT) + " " + operation.getValue())
                .collect(Collectors.toSet());
    }

    private static List<String> operationIds(JsonNode description) {
        return operations(description).map(operation -> description.path("paths").path(operation.getValue())
                .path(operation.getKey()).path("operationId").asString()).toList();
    }

    /** Each operation as its HTTP method (lowercase, the key of the description) and its path. */
    private static Stream<Map.Entry<String, String>> operations(JsonNode description) {
        return description.path("paths").properties().stream()
                .flatMap(path -> path.getValue().propertyNames().stream()
                        .filter(HTTP_METHODS::contains)
                        .map(method -> Map.entry(method, path.getKey())));
    }
}
