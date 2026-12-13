package com.novelrealm.module.account.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

record LoginRequest(
        @NotBlank(message = "{FIELD_REQUIRED}")
        @Email(message = "{INVALID_FORMAT}")
        String email,

        @NotBlank(message = "{FIELD_REQUIRED}")
        String password
) {}
