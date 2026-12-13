package com.novelrealm.module.account.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;

class AdminAccessServiceTest {

    private final AdminAccessService guard = new AdminAccessService(" Admin@Example.com ,, other@example.com ");

    @Test
    void listedEmailsAreAdministratorsWhateverTheirCaseAndSpaces() {
        assertThat(guard.isAdmin("admin@example.com")).isTrue();
        assertThat(guard.isAdmin(" OTHER@example.COM ")).isTrue();
        assertThat(guard.isAdmin("reader@example.com")).isFalse();
    }

    @Test
    void anEmptyListMakesNobodyAnAdministrator() {
        AdminAccessService closed = new AdminAccessService("");

        assertThat(closed.isAdmin("admin@example.com")).isFalse();
    }

    @Test
    void aMissingOrBlankEmailIsNotAnAdministrator() {
        assertThat(guard.isAdmin(null)).isFalse();
        assertThat(guard.isAdmin("  ")).isFalse();
    }

    @Test
    void requireRefusesAMissingAuthenticationAndAReader() {
        assertThatThrownBy(() -> guard.require(null))
                .isInstanceOf(AdminAccessDeniedException.class)
                .extracting(exception -> ((AdminAccessDeniedException) exception).code().name())
                .isEqualTo("ADMIN_ONLY");
        assertThatThrownBy(() -> guard.require(signedIn("reader@example.com")))
                .isInstanceOf(AdminAccessDeniedException.class);
    }

    @Test
    void requireLetsAnAdministratorThrough() {
        assertThatCode(() -> guard.require(signedIn("ADMIN@example.com"))).doesNotThrowAnyException();
    }

    private static TestingAuthenticationToken signedIn(String email) {
        return new TestingAuthenticationToken(email, null);
    }
}
