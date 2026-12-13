package com.novelrealm.module.account.profile;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.novelrealm.module.account.user.PasswordLengthValidator;

record ChangePasswordRequest(
        @NotBlank(message = "{CURRENT_PASSWORD_REQUIRED}")
        String currentPassword,

        @NotBlank(message = "{NEW_PASSWORD_REQUIRED}")
        @Size(min = 8, message = "{PASSWORD_TOO_SHORT}")
        @PasswordLengthValidator.WithinBcryptLimit
        String newPassword
) {}
