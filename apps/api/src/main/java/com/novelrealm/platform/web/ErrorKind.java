package com.novelrealm.platform.web;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.http.HttpStatus;
import org.springframework.util.ClassUtils;

public interface ErrorKind {

    String name();

    HttpStatus status();

    List<String> args();

    enum Platform implements ErrorKind {
        VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
        MALFORMED_BODY(HttpStatus.BAD_REQUEST),
        INVALID_PARAMETER(HttpStatus.BAD_REQUEST),
        MISSING_PARAMETER(HttpStatus.BAD_REQUEST),
        SIZE_OUT_OF_RANGE(HttpStatus.BAD_REQUEST),
        FILE_TOO_LARGE(HttpStatus.BAD_REQUEST),
        METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED),
        INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR),
        FIELD_REQUIRED(HttpStatus.BAD_REQUEST),
        VALUE_TOO_SMALL(HttpStatus.BAD_REQUEST),
        VALUE_TOO_LARGE(HttpStatus.BAD_REQUEST),
        INVALID_ID(HttpStatus.BAD_REQUEST),
        INVALID_FORMAT(HttpStatus.BAD_REQUEST),
        UNSAFE_CHARACTER(HttpStatus.BAD_REQUEST),
        PAGE_SIZE_OUT_OF_RANGE(HttpStatus.BAD_REQUEST),
        INVALID_CURSOR(HttpStatus.BAD_REQUEST),
        UPLOAD_MISSING(HttpStatus.BAD_REQUEST),
        UPLOAD_UNSUPPORTED_FORMAT(HttpStatus.BAD_REQUEST),
        UPLOAD_TOO_LARGE(HttpStatus.BAD_REQUEST),
        IMAGE_UNREADABLE(HttpStatus.BAD_REQUEST),
        IMAGE_TOO_LARGE(HttpStatus.BAD_REQUEST),
        STALE_SELECTION(HttpStatus.CONFLICT),
        CATEGORY_NOT_EMPTY(HttpStatus.CONFLICT),
        CATEGORY_SELECTION_REQUIRED(HttpStatus.CONFLICT),
        INVALID_SELECTION(HttpStatus.BAD_REQUEST),
        REQUEST_INVALID(HttpStatus.BAD_REQUEST),
        AUTHENTICATION_REQUIRED(HttpStatus.UNAUTHORIZED),
        ACCOUNT_DELETED(HttpStatus.UNAUTHORIZED),
        ACCESS_FORBIDDEN(HttpStatus.FORBIDDEN),
        RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND),
        RESPONSE_NOT_ACCEPTABLE(HttpStatus.NOT_ACCEPTABLE),
        REQUEST_CONFLICT(HttpStatus.CONFLICT),
        RESOURCE_GONE(HttpStatus.GONE),
        UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE),
        TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS),
        SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE),
        HTTP_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

        private final HttpStatus status;

        Platform(HttpStatus status) {
            this.status = status;
        }

        @Override
        public HttpStatus status() {
            return status;
        }

        @Override
        public List<String> args() {
            return switch (this) {
                case INVALID_PARAMETER, MISSING_PARAMETER -> List.of("name");
                case SIZE_OUT_OF_RANGE, PAGE_SIZE_OUT_OF_RANGE -> List.of("min", "max");
                case VALUE_TOO_SMALL, VALUE_TOO_LARGE -> List.of("value");
                case UPLOAD_TOO_LARGE -> List.of("maxMegabytes");
                case HTTP_ERROR -> List.of("status");
                default -> List.of();
            };
        }
    }
}

final class ErrorCatalog {

    private static final Map<String, ErrorKind> CODES = discover();

    private ErrorCatalog() {
    }

    static Map<String, ErrorKind> codes() {
        return CODES;
    }

    private static Map<String, ErrorKind> discover() {
        var scanner = new ClassPathScanningCandidateComponentProvider(false) {
            @Override
            protected boolean isCandidateComponent(AnnotatedBeanDefinition definition) {
                return Enum.class.getName().equals(definition.getMetadata().getSuperClassName());
            }
        };

        scanner.addIncludeFilter(new AssignableTypeFilter(ErrorKind.class));

        return scanner.findCandidateComponents("com.novelrealm").stream()
                .map(candidate -> ClassUtils.resolveClassName(
                        Objects.requireNonNull(candidate.getBeanClassName()), ErrorKind.class.getClassLoader()))
                .flatMap(type -> Arrays.stream(type.getEnumConstants()))
                .map(ErrorKind.class::cast)
                .collect(Collectors.toUnmodifiableMap(ErrorKind::name, Function.identity()));
    }
}
