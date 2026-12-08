package com.novelrealm.module.account.user;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import org.jspecify.annotations.Nullable;

/**
 * Keeps a new password within what bcrypt hashes: 72 bytes in UTF-8, so fewer characters once accented letters are
 * used, which {@code @Size} cannot count. The encoder refuses a longer one with an error no handler maps. Sign-in keeps
 * no such limit: bcrypt reads only the first 72 bytes there, and accounts created before the limit still sign in.
 */
public class PasswordLengthValidator implements ConstraintValidator<PasswordLengthValidator.WithinBcryptLimit, String> {

    static final int MAX_BYTES = 72;

    /** A null password is left to {@code @NotBlank}. */
    @Override
    public boolean isValid(@Nullable String password, ConstraintValidatorContext context) {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }

    @Documented
    @Constraint(validatedBy = PasswordLengthValidator.class)
    @Target(ElementType.FIELD)
    @Retention(RetentionPolicy.RUNTIME)
    public @interface WithinBcryptLimit {

        String message() default
                "Le mot de passe est trop long : 72 caractères au plus, moins avec des lettres accentuées";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }
}
