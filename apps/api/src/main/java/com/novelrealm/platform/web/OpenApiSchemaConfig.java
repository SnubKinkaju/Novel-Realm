package com.novelrealm.platform.web;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;

/**
 * The conventions of the component schemas of the OpenAPI description, once springdoc has derived them from the
 * controllers: the error bodies that {@link OpenApiConfig} refers to on every operation, and which of the properties of
 * each schema are required.
 */
@Configuration
class OpenApiSchemaConfig {

    static final String SCHEMA_REFERENCE = "#/components/schemas/";

    private static final List<Class<?>> ERROR_BODIES = List.of(ErrorResponse.class, ValidationErrorResponse.class);

    @Bean
    OpenApiCustomizer schemaConventions() {
        return openApi -> {
            Components components = openApi.getComponents();
            ERROR_BODIES.forEach(type -> ModelConverters.getInstance()
                    .readAll(new AnnotatedType(type))
                    .forEach(components::addSchemas));
            describeErrorCodes(components);
            requireProperties(openApi);
        };
    }

    private static void describeErrorCodes(Components components) {
        Map<String, Map<String, Object>> catalog = new TreeMap<>();
        ErrorCatalog.codes().forEach((name, code) -> catalog.put(name,
                Map.of("status", code.status().value(), "args", code.args())));

        for (Class<?> body : List.of(ErrorResponse.class, ValidationErrorResponse.class, ValidationErrorResponse.FieldViolation.class)) {
            Schema<?> schema = Objects.requireNonNull(components.getSchemas().get(body.getSimpleName()));
            Schema<?> code = Objects.requireNonNull(schema.getProperties().get("code"));
            code.addExtension("x-error-codes", catalog);
        }
    }

    /**
     * A property is required when the client can count on it. Every property of a body the API answers is: Jackson
     * writes the null ones too. A body only the client sends requires its properties that are not nullable.
     */
    static void requireProperties(OpenAPI openApi) {
        Map<String, Schema> schemas = openApi.getComponents().getSchemas();
        Set<String> answered = new HashSet<>();
        answeredSchemas(openApi).forEach(schema -> collectReferences(schema, schemas, answered));
        schemas.forEach((name, component) -> {
            Schema<?> schema = component;
            Map<String, Schema> properties = schema.getProperties();

            if (properties == null) {
                return;
            }

            List<String> alreadyRequired = Objects.requireNonNullElse(schema.getRequired(), List.of());
            List<String> required = properties.entrySet().stream()
                    .filter(property -> answered.contains(name)
                            || alreadyRequired.contains(property.getKey())
                            || !Boolean.TRUE.equals(property.getValue().getNullable()))
                    .map(Map.Entry::getKey)
                    .toList();
            schema.setRequired(required.isEmpty() ? null : new ArrayList<>(required));
        });
    }

    private static Stream<Schema> answeredSchemas(OpenAPI openApi) {
        return openApi.getPaths().values().stream()
                .map(PathItem::readOperations)
                .flatMap(Collection::stream)
                .map(Operation::getResponses)
                .filter(Objects::nonNull)
                .flatMap(responses -> responses.values().stream())
                .map(ApiResponse::getContent)
                .filter(Objects::nonNull)
                .flatMap(content -> content.values().stream())
                .map(io.swagger.v3.oas.models.media.MediaType::getSchema)
                .filter(Objects::nonNull);
    }

    /** Adds to {@code names} the component schemas this schema refers to, at any depth. */
    private static void collectReferences(Schema<?> schema, Map<String, Schema> schemas, Set<String> names) {
        if (schema.get$ref() != null) {
            String name = schema.get$ref().substring(SCHEMA_REFERENCE.length());

            if (names.add(name) && schemas.containsKey(name)) {
                collectReferences(schemas.get(name), schemas, names);
            }

            return;
        }

        List<Schema> nested = new ArrayList<>();

        if (schema.getProperties() != null) {
            nested.addAll(schema.getProperties().values());
        }

        if (schema.getItems() != null) {
            nested.add(schema.getItems());
        }

        if (schema.getAdditionalProperties() instanceof Schema<?> values) {
            nested.add(values);
        }

        Stream.of(schema.getAllOf(), schema.getAnyOf(), schema.getOneOf())
                .filter(Objects::nonNull)
                .forEach(nested::addAll);
        nested.forEach(child -> collectReferences(child, schemas, names));
    }
}
