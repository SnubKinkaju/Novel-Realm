package com.novelrealm.platform.web;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import jakarta.validation.ConstraintViolation;

import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import com.novelrealm.platform.web.ErrorKind.Platform;
import com.novelrealm.platform.web.ErrorResponse.Messages;

public record ValidationErrorResponse(int status, String code, Map<String, String> args, String message,
        Map<String, String> errors, List<FieldViolation> violations, Instant timestamp) implements ErrorBody {

    public record FieldViolation(String field, String code, Map<String, String> args, String message) {

        static FieldViolation from(String field, ErrorResponse error) {
            return new FieldViolation(field, error.code(), error.args(), error.message());
        }
    }

    private static final Pattern CODE_TEMPLATE = Pattern.compile("\\{([A-Z][A-Z0-9_]*)}");

    static ValidationErrorResponse from(Errors errors, Messages messages) {
        return body(messages.body(Platform.VALIDATION_FAILED), fields(errors, messages));
    }

    static ValidationErrorResponse from(HandlerMethodValidationException exception, Messages messages) {
        var violations = new ArrayList<FieldViolation>();

        for (ParameterValidationResult result : exception.getParameterValidationResults()) {
            violations.addAll(result instanceof ParameterErrors errors
                    ? fields(errors, messages) : parameters(result, messages));
        }

        ErrorResponse summary = messages.body(Platform.VALIDATION_FAILED);

        if (violations.size() == 1 && exception.getParameterValidationResults().stream().noneMatch(ParameterErrors.class::isInstance)) {
            FieldViolation first = violations.getFirst();
            summary = new ErrorResponse(summary.status(), first.code(), first.args(), first.message(), summary.timestamp());
        }

        return body(summary, violations);
    }

    static ValidationErrorResponse body(ErrorResponse summary, List<FieldViolation> violations) {
        Map<String, String> errors = new LinkedHashMap<>();
        violations.forEach(violation -> errors.put(violation.field(), violation.message()));

        return new ValidationErrorResponse(summary.status(), summary.code(), summary.args(), summary.message(),
                errors, violations, summary.timestamp());
    }

    private static List<FieldViolation> fields(Errors errors, Messages messages) {
        return errors.getAllErrors().stream().map(error -> field(error, messages)).toList();
    }

    private static FieldViolation field(ObjectError error, Messages messages) {
        String name = error instanceof FieldError field ? field.getField() : error.getObjectName();

        if (error.contains(ConstraintViolation.class)) {
            return violation(name, error.unwrap(ConstraintViolation.class), messages);
        }

        return FieldViolation.from(name, messages.body(Platform.INVALID_PARAMETER, Map.of("name", name)));
    }

    private static List<FieldViolation> parameters(ParameterValidationResult result, Messages messages) {
        var parameter = result.getMethodParameter();
        RequestParam query = parameter.getParameterAnnotation(RequestParam.class);
        String name = query != null && !query.name().isEmpty() ? query.name()
                : Objects.requireNonNullElse(parameter.getParameterName(), "parameter");

        return result.getResolvableErrors().stream()
                .map(error -> violation(name, result.unwrap(error, ConstraintViolation.class), messages))
                .toList();
    }

    private static FieldViolation violation(String field, ConstraintViolation<?> violation, Messages messages) {
        var descriptor = violation.getConstraintDescriptor();
        var annotation = descriptor.getAnnotation().annotationType();
        String template = violation.getMessageTemplate();
        var key = CODE_TEMPLATE.matcher(template);

        if (key.matches()) {
            ErrorKind code = ErrorCatalog.codes().getOrDefault(key.group(1), Platform.VALIDATION_FAILED);

            return FieldViolation.from(field, messages.body(code, descriptor.getAttributes()));
        }

        if (template.equals("{" + annotation.getName() + ".message}")) {
            return FieldViolation.from(field, messages.body(defaultCode(annotation.getSimpleName()), descriptor.getAttributes()));
        }

        return new FieldViolation(field, Platform.VALIDATION_FAILED.name(), Map.of(), violation.getMessage());
    }

    private static ErrorKind defaultCode(String constraint) {
        return switch (constraint) {
            case "NotNull", "NotBlank", "NotEmpty" -> Platform.FIELD_REQUIRED;
            case "Size" -> Platform.SIZE_OUT_OF_RANGE;
            case "Min", "DecimalMin" -> Platform.VALUE_TOO_SMALL;
            case "Max", "DecimalMax" -> Platform.VALUE_TOO_LARGE;
            case "Positive" -> Platform.INVALID_ID;
            case "Pattern", "Email" -> Platform.INVALID_FORMAT;
            default -> Platform.VALIDATION_FAILED;
        };
    }
}
