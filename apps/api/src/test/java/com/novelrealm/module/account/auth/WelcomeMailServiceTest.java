package com.novelrealm.module.account.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.novelrealm.platform.mail.MailService;

class WelcomeMailServiceTest {

    private final MailService mailService = mock(MailService.class);
    private final WelcomeMailService welcomeMail = new WelcomeMailService(mailService, "https://novel.example");

    @Test
    void theWelcomeMailGreetsThePseudoAndLinksToTheSite() {
        welcomeMail.send("alice@example.com", "Alice");

        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(mailService).sendHtml(eq("alice@example.com"), eq(WelcomeMailService.SUBJECT), html.capture());
        assertThat(html.getValue()).contains("Bienvenue, Alice !", "href=\"https://novel.example/login\"");
    }
}
