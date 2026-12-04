package com.novelrealm.platform.web;

import java.lang.reflect.Field;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.customizers.ParameterCustomizer;
import org.springdoc.core.extractor.DelegatingMethodParameter;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.BindParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.core.jackson.ModelResolver;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import tools.jackson.databind.JsonNode;

/**
 * The conventions of the OpenAPI description that springdoc derives from the controllers, so that the controllers carry
 * no annotation for it: one tag per controller, operationIds {@code <Tag>_<method>}, the bearer token or the cookie on
 * every operation but those of a controller annotated with an empty {@code @SecurityRequirements}, and the error bodies
 * of {@link GlobalExceptionHandler} and of the modules' handlers. The nullability of a property is that of its record
 * component: jSpecify {@code @Nullable} where it may be null, which springdoc writes {@code nullable}, and never null
 * otherwise. {@link OpenApiSchemaConfig} holds the conventions of the component schemas. The description is committed
 * as {@code apps/api/openapi.json}; {@code OpenApiContractGateTest} keeps it in step.
 */
@Configuration
class OpenApiConfig {

    static final String TITLE = "Novel Realm API";
    // A fixed version rather than the Gradle one: the committed description changes only when the contract does.
    static final String VERSION = "1";
    static final String BEARER = "bearerAuth";
    static final String COOKIE = "cookieAuth";
    static final String DEFAULT_RESPONSE = "default";
    static final String INVALID_BODY = "400";
    static final String UNAUTHENTICATED = "401";

    private static final String CONTROLLER_SUFFIX = "Controller";

    static {
        // Each enum becomes one named schema that the properties reference, hence one Kotlin enum class per Java enum.
        ModelResolver.enumsAsRef = true;
        SpringDocUtils.getConfig()
                // Without it, default-flat-param-object flattens an uploaded file into the getters of MultipartFile
                // instead of describing a multipart body.
                .addSimpleTypesForParameterObject(MultipartFile.class)
                // A Jackson 3 tree is free-form JSON: swagger-core, on Jackson 2, would describe its getters.
                .replaceWithSchema(JsonNode.class, new ObjectSchema());
    }

    @Bean
    OpenAPI openApi(@Value("${app.jwt.cookie-name}") String cookieName) {
        return new OpenAPI()
                .info(new Info().title(TITLE).version(VERSION))
                // Relative, so that neither the host of the tests nor that of the stack enters the description.
                .servers(List.of(new Server().url("/")))
                .components(new Components()
                        .addSecuritySchemes(BEARER, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"))
                        .addSecuritySchemes(COOKIE, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.COOKIE).name(cookieName)))
                .security(List.of(
                        new SecurityRequirement().addList(BEARER),
                        new SecurityRequirement().addList(COOKIE)));
    }

    @Bean
    OperationCustomizer operationConventions() {
        return OpenApiConfig::applyConventions;
    }

    @Bean
    ParameterCustomizer queryParameterConventions() {
        return OpenApiConfig::applyQueryConventions;
    }

    /**
     * A query parameter flattened from a record takes the name of its {@link BindParam}, the name Spring binds, rather
     * than that of the record component. A query parameter is never {@code nullable}: a query says null by leaving the
     * parameter out, which {@code required: false} already allows.
     */
    static io.swagger.v3.oas.models.parameters.@Nullable Parameter applyQueryConventions(
            io.swagger.v3.oas.models.parameters.@Nullable Parameter parameter, MethodParameter methodParameter) {
        if (parameter == null || !ParameterIn.QUERY.toString().equals(parameter.getIn())) {
            return parameter;
        }

        if (parameter.getSchema() != null) {
            parameter.getSchema().setNullable(null);
        }

        if (methodParameter instanceof DelegatingMethodParameter flattened && flattened.getField() != null) {
            String bound = boundName(flattened.getField());

            if (bound != null) {
                parameter.setName(bound);
            }
        }

        return parameter;
    }

    static Operation applyConventions(Operation operation, HandlerMethod handler) {
        String tag = tagOf(handler);
        operation.setTags(List.of(tag));
        operation.setOperationId(tag + "_" + handler.getMethod().getName());

        ApiResponses responses = operation.getResponses() == null ? new ApiResponses() : operation.getResponses();
        responses.addApiResponse(DEFAULT_RESPONSE, errorResponse("Error", ErrorResponse.class));

        if (hasValidatedBody(handler)) {
            responses.addApiResponse(INVALID_BODY, errorResponse("Invalid body", ValidationErrorResponse.class));
        }

        if (isPublic(handler)) {
            operation.setSecurity(List.of());
        } else {
            responses.addApiResponse(UNAUTHENTICATED, new ApiResponse().description("Not authenticated"));
        }

        operation.setResponses(responses);

        if (uploadsFile(handler)) {
            describeMultipartBody(operation);
        }

        return operation;
    }

    static String tagOf(HandlerMethod handler) {
        String name = handler.getBeanType().getSimpleName();

        return name.endsWith(CONTROLLER_SUFFIX) ? name.substring(0, name.length() - CONTROLLER_SUFFIX.length()) : name;
    }

    private static boolean hasValidatedBody(HandlerMethod handler) {
        return Arrays.stream(handler.getMethodParameters())
                .anyMatch(parameter -> parameter.hasParameterAnnotation(RequestBody.class)
                        && parameter.hasParameterAnnotation(Valid.class));
    }

    private static boolean uploadsFile(HandlerMethod handler) {
        return Arrays.stream(handler.getMethodParameters())
                .anyMatch(parameter -> MultipartFile.class.isAssignableFrom(parameter.getParameterType()));
    }

    /**
     * springdoc gives the body of an upload the media type of the mapping, which declares none (so that a request that
     * is not multipart keeps failing on its missing part rather than with a 415): the body is renamed multipart.
     */
    private static void describeMultipartBody(Operation operation) {
        io.swagger.v3.oas.models.parameters.RequestBody body = operation.getRequestBody();

        if (body == null || body.getContent() == null || body.getContent().isEmpty()) {
            return;
        }

        Content content = new Content();
        content.addMediaType(MediaType.MULTIPART_FORM_DATA_VALUE, body.getContent().values().iterator().next());
        body.content(content).required(true);
    }

    /** Public: the controller or the method carries {@code @SecurityRequirements} with no requirement in it. */
    private static boolean isPublic(HandlerMethod handler) {
        SecurityRequirements requirements = AnnotatedElementUtils.findMergedAnnotation(
                handler.getMethod(), SecurityRequirements.class);
        if (requirements == null) {
            requirements = AnnotatedElementUtils.findMergedAnnotation(
                    handler.getBeanType(), SecurityRequirements.class);
        }

        return requirements != null && requirements.value().length == 0;
    }

    /** The {@link BindParam} of the canonical constructor parameter of this record component, if any. */
    private static @Nullable String boundName(Field field) {
        Class<?> type = field.getDeclaringClass();

        if (!type.isRecord()) {
            return null;
        }

        RecordComponent[] components = type.getRecordComponents();
        Class<?>[] parameterTypes = Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
        Parameter[] parameters;

        try {
            parameters = type.getDeclaredConstructor(parameterTypes).getParameters();
        } catch (NoSuchMethodException exception) {
            return null;
        }

        for (int index = 0; index < components.length; index++) {
            BindParam bound = parameters[index].getAnnotation(BindParam.class);

            if (components[index].getName().equals(field.getName()) && bound != null) {
                return bound.value();
            }
        }

        return null;
    }

    private static ApiResponse errorResponse(String description, Class<?> body) {
        Schema<?> reference = new Schema<>().$ref(OpenApiSchemaConfig.SCHEMA_REFERENCE + body.getSimpleName());

        return new ApiResponse()
                .description(description)
                .content(new Content().addMediaType(MediaType.APPLICATION_JSON_VALUE,
                        new io.swagger.v3.oas.models.media.MediaType().schema(reference)));
    }
}
