package com.ims.backend.modules.auth.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.auth.password-reset-frontend-url}")
    private String passwordResetFrontendUrl;

    @Value("${app.auth.login-frontend-url:http://localhost:3000/login}")
    private String loginFrontendUrl;

    @Value("${app.auth.mail-from:noreply@ims.local}")
    private String mailFrom;

    public void sendPasswordResetEmail(String email, String rawToken) {
        String resetUrl = UriComponentsBuilder.fromUriString(passwordResetFrontendUrl)
                .queryParam("token", rawToken)
                .build()
                .encode()
                .toUriString();
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
            helper.setFrom(mailFrom);
            helper.setTo(email);
            helper.setSubject("Reset your IMS password");
            helper.setText("Use this link within 15 minutes to reset your password:\n\n" + resetUrl, false);
            mailSender.send(message);
        } catch (MessagingException | MailException ex) {
            throw new IllegalStateException("Password reset email could not be sent", ex);
        }
    }

    public void sendTemporaryCredentialsEmail(String email, String fullName, String temporaryPassword) {
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
            helper.setFrom(mailFrom);
            helper.setTo(email);
            helper.setSubject("Your IMS account is ready");
            helper.setText(
                    "Hello " + fullName + ",\n\n"
                            + "Your IMS account has been created. Sign in at " + loginFrontendUrl
                            + " using this temporary password:\n\n"
                            + temporaryPassword
                            + "\n\nYou will be required to change this password after signing in.",
                    false
            );
            mailSender.send(message);
        } catch (MessagingException | MailException ex) {
            throw new IllegalStateException("Temporary credentials email could not be sent", ex);
        }
    }
}
