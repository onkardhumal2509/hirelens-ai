package com.hirelens.ai.user;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mail.javamail.JavaMailSender;

class PasswordResetMailServiceTests {
    @Test
    void refusesToCreateResetTokenWhenMailSenderIsNotConfigured() {
        PasswordResetTokenRepository tokenRepository = mock(PasswordResetTokenRepository.class);
        StaticListableBeanFactory beanFactory = new StaticListableBeanFactory();
        PasswordResetMailService service = new PasswordResetMailService(
                tokenRepository, beanFactory.getBeanProvider(JavaMailSender.class),
                "hirelens@example.com", "https://hirelens.example.com");

        PasswordResetDeliveryException exception = assertThrows(PasswordResetDeliveryException.class,
                () -> service.sendResetLink(new AppUser(
                        "user@example.com", "password-hash", "Test User", AppUser.AuthProvider.LOCAL)));

        assertTrue(exception.getMessage().contains("not configured"));
        verify(tokenRepository, never()).save(any(PasswordResetToken.class));
    }
}
