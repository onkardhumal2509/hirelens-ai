package com.hirelens.ai.user;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.MailException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class PasswordResetMailService {
    private final PasswordResetTokenRepository tokenRepository;
    private final ObjectProvider<JavaMailSender> mailSender;
    private final String from;
    private final String baseUrl;

    public PasswordResetMailService(
            PasswordResetTokenRepository tokenRepository,
            ObjectProvider<JavaMailSender> mailSender,
            @Value("${hirelens.mail.from:}") String from,
            @Value("${hirelens.app.base-url:http://localhost:8080}") String baseUrl) {
        this.tokenRepository = tokenRepository;
        this.mailSender = mailSender;
        this.from = from;
        this.baseUrl = baseUrl;
    }

    public void sendResetLink(AppUser user) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (from == null || from.isBlank() || sender == null) {
            throw new PasswordResetDeliveryException(
                    "Password reset email is not configured. Configure MAIL_FROM and SMTP settings before using password recovery.");
        }

        String token = UUID.randomUUID().toString();
        PasswordResetToken resetToken = tokenRepository.save(new PasswordResetToken(
                token, user, Instant.now().plus(30, ChronoUnit.MINUTES)));

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(user.getEmail());
        message.setSubject("Reset your HireLens password");
        message.setText("Reset your password: " + baseUrl + "/?resetToken=" + token);
        try {
            sender.send(message);
        } catch (MailException exception) {
            tokenRepository.delete(resetToken);
            throw new PasswordResetDeliveryException(
                    "Password reset email could not be sent. Check the SMTP settings and try again.", exception);
        }
    }
}
