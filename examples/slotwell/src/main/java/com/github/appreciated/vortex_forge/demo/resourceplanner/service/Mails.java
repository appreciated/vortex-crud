package com.github.appreciated.vortex_forge.demo.resourceplanner.service;

import jakarta.mail.MessagingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/** Sends emails. A failure is only logged, because the change that the email tells about has been saved already. */
@Component
class Mails {
    private static final Logger log = LoggerFactory.getLogger(Mails.class);
    private final ObjectProvider<JavaMailSender> emailSender;
    private final String sender;

    Mails(ObjectProvider<JavaMailSender> emailSender, @Value("${slotwell.mail-sender}") String sender) {
        this.emailSender = emailSender;
        this.sender = sender;
    }

    void send(String recipient, String subject, String html) {
        try {
            var mailServer = emailSender.getIfAvailable();
            if (mailServer == null) {
                log.info("Mock email: {}", subject);
                return;
            }
            var message = mailServer.createMimeMessage();
            var content = new MimeMessageHelper(message, "UTF-8");
            content.setFrom(sender);
            content.setTo(recipient);
            content.setSubject(subject);
            content.setText(html, true);
            mailServer.send(message);
        } catch (MessagingException | RuntimeException failure) {
            log.error("Failed to send email", failure);
        }
    }
}
