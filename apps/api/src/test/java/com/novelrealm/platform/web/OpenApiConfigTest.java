package com.novelrealm.platform.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Objects;

import jakarta.validation.Valid;

import org.junit.jupiter.api.Test;
import org.springdoc.core.extractor.DelegatingMethodParameter;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.BindParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.QueryParameter;
import io.swagger.v3.oas.models.responses.ApiResponse;

class OpenApiConfigTest {

    @Test
    void theTagIsTheControllerNameWithoutItsSuffix() throws NoSuchMethodException {
        assertThat(OpenApiConfig.tagOf(handler(new LibraryEntryController(), "list"))).isEqualTo("LibraryEntry");
    }

    @Test
    void theOperationIdIsTheTagThenTheMethod() throws NoSuchMethodException {
        Operation operation = OpenApiConfig.applyConventions(new Operation(), handler(new LibraryEntryController(), "list"));

        assertThat(operation.getOperationId()).isEqualTo("LibraryEntry_list");
        assertThat(operation.getTags()).containsExactly("LibraryEntry");
    }

    @Test
    void aSecuredOperationAnswersAnErrorBodyAndABodiless401() throws NoSuchMethodException {
        Operation operation = OpenApiConfig.applyConventions(new Operation(), handler(new LibraryEntryController(), "list"));

        assertThat(operation.getSecurity()).isNull();
        assertThat(operation.getResponses()).containsOnlyKeys(OpenApiConfig.DEFAULT_RESPONSE, OpenApiConfig.UNAUTHENTICATED);
        assertThat(response(operation, OpenApiConfig.UNAUTHENTICATED).getContent()).isNull();
        assertThat(schemaOf(response(operation, OpenApiConfig.DEFAULT_RESPONSE).getContent()))
                .isEqualTo("#/components/schemas/ErrorResponse");
    }

    @Test
    void aValidatedBodyAddsTheValidationErrorBody() throws NoSuchMethodException {
        Operation operation = OpenApiConfig.applyConventions(new Operation(), handler(new LibraryEntryController(), "add"));

        assertThat(schemaOf(response(operation, OpenApiConfig.INVALID_BODY).getContent()))
                .isEqualTo("#/components/schemas/ValidationErrorResponse");
    }

    @Test
    void anOperationOfAPublicControllerHasNoSecurityAndNo401() throws NoSuchMethodException {
        Operation operation = OpenApiConfig.applyConventions(new Operation(), handler(new SignInController(), "login"));

        assertThat(operation.getSecurity()).isEmpty();
        assertThat(operation.getResponses()).doesNotContainKey(OpenApiConfig.UNAUTHENTICATED);
    }

    @Test
    void anUploadIsAMultipartBody() throws NoSuchMethodException {
        Operation operation = new Operation().requestBody(new io.swagger.v3.oas.models.parameters.RequestBody()
                .content(new Content().addMediaType(MediaType.APPLICATION_JSON_VALUE,
                        new io.swagger.v3.oas.models.media.MediaType())));

        OpenApiConfig.applyConventions(operation, handler(new LibraryEntryController(), "upload"));

        assertThat(operation.getRequestBody().getContent()).containsOnlyKeys(MediaType.MULTIPART_FORM_DATA_VALUE);
        assertThat(operation.getRequestBody().getRequired()).isTrue();
    }

    @Test
    void aFlattenedQueryParameterTakesTheNameSpringBindsAndIsNeverNullable() throws NoSuchFieldException {
        Parameter search = new QueryParameter().name("search").schema(new StringSchema().nullable(true));

        OpenApiConfig.applyQueryConventions(search, flattened(NoteSearchRequest.class, "search"));

        assertThat(search.getName()).isEqualTo("q");
        assertThat(search.getSchema().getNullable()).isNull();
    }

    /** The parameter springdoc flattens out of a query record, which only springdoc builds. */
    private static MethodParameter flattened(Class<?> query, String component) throws NoSuchFieldException {
        DelegatingMethodParameter parameter = mock(DelegatingMethodParameter.class);
        when(parameter.getField()).thenReturn(query.getDeclaredField(component));

        return parameter;
    }

    private static HandlerMethod handler(Object controller, String method) throws NoSuchMethodException {
        return new HandlerMethod(controller, Arrays.stream(controller.getClass().getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals(method))
                .findFirst()
                .orElseThrow(() -> new NoSuchMethodException(method)));
    }

    private static ApiResponse response(Operation operation, String code) {
        return Objects.requireNonNull(operation.getResponses().get(code));
    }

    private static String schemaOf(Content content) {
        return Objects.requireNonNull(content.get(MediaType.APPLICATION_JSON_VALUE)).getSchema().get$ref();
    }

    static class LibraryEntryController {

        String list() {
            return "";
        }

        String add(@Valid @RequestBody String body) {
            return body;
        }

        String upload(@RequestParam("file") MultipartFile file) {
            return file.getName();
        }
    }

    record NoteSearchRequest(@BindParam("q") String search, Integer page) {
    }

    @SecurityRequirements
    static class SignInController {

        String login(@RequestBody String body) {
            return body;
        }
    }
}
