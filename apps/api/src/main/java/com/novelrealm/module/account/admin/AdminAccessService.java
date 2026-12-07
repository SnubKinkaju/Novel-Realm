package com.novelrealm.module.account.admin;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.novelrealm.module.account.user.UserEntity;

/**
 * The administrators are the emails of {@code app.admin-emails}, separated by commas and compared without case. The
 * project has no roles (the JWT carries no authority), so this allow-list is the only way in, and it fails closed: an
 * empty list makes nobody an administrator.
 */
@Service
public class AdminAccessService {

    private static final String SEPARATOR = ",";

    private final Set<String> adminEmails;

    AdminAccessService(@Value("${app.admin-emails:}") String adminEmails) {
        this.adminEmails = parse(adminEmails);
    }

    public boolean isAdmin(@Nullable String email) {
        if (email == null || email.isBlank()) {
            return false;
        }

        return adminEmails.contains(UserEntity.normalizeEmail(email));
    }

    /**
     * Lets an administrator through.
     *
     * @throws AdminAccessDeniedException when the caller is not an administrator
     */
    public void require(@Nullable Authentication authentication) {
        if (authentication == null || !isAdmin(authentication.getName())) {
            throw new AdminAccessDeniedException();
        }
    }

    private static Set<String> parse(String adminEmails) {
        if (adminEmails == null || adminEmails.isBlank()) {
            return Set.of();
        }

        return Arrays.stream(adminEmails.split(SEPARATOR))
                .filter(email -> !email.isBlank())
                .map(UserEntity::normalizeEmail)
                .collect(Collectors.toUnmodifiableSet());
    }
}
