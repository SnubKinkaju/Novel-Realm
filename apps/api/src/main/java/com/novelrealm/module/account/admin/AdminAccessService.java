package com.novelrealm.module.account.admin;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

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

    public boolean isAdmin(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }

        return adminEmails.contains(normalize(email));
    }

    /** @throws AdminAccessDeniedException when the caller is not an administrator */
    public void require(Authentication authentication) {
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
                .map(AdminAccessService::normalize)
                .collect(Collectors.toUnmodifiableSet());
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
