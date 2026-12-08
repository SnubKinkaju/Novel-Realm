package com.novelrealm.platform.mail;

import java.nio.charset.StandardCharsets;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/** Sends the mails of the application, from the address of the mail account. */
@Service
public class MailService {

    private static final String PREPARATION_FAILURE = "Could not prepare the mail \"%s\"";
    private static final boolean MULTIPART = true;
    private static final boolean HTML = true;

    private final JavaMailSender mailSender;
    private final String fromAddress;

    MailService(JavaMailSender mailSender, @Value("${spring.mail.username}") String fromAddress) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    /**
     * Sends an HTML mail from the address of the site.
     *
     * @throws org.springframework.mail.MailException when the message cannot be built or sent
     */
    public void sendHtml(String toAddress, String subject, String html) {
        MimeMessage message = mailSender.createMimeMessage();

        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, MULTIPART, StandardCharsets.UTF_8.name());
            helper.setFrom(fromAddress);
            helper.setTo(toAddress);
            helper.setSubject(subject);
            helper.setText(html, HTML);
        } catch (MessagingException exception) {
            throw new MailPreparationException(PREPARATION_FAILURE.formatted(subject), exception);
        }

        mailSender.send(message);
    }
}
