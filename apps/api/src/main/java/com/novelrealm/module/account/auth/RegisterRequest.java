package com.novelrealm.module.account.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.novelrealm.module.account.user.PasswordLengthValidator;

record RegisterRequest(
        @NotBlank(message = "{PSEUDO_REQUIRED}")
        @Size(min = 3, max = 30, message = "{PSEUDO_LENGTH}")
        String pseudo,

        @NotBlank(message = "{EMAIL_REQUIRED}")
        @Email(message = "{EMAIL_INVALID}")
        @Size(min = 3, max = 255, message = "{EMAIL_LENGTH}")
        String email,

        @NotBlank(message = "{PASSWORD_REQUIRED}")
        @Size(min = 8, message = "{PASSWORD_TOO_SHORT}")
        @PasswordLengthValidator.WithinBcryptLimit
        String password
) {}
