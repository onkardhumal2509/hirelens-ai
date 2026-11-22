package com.hirelens.ai.user;

public class PasswordResetDeliveryException extends RuntimeException {
    public PasswordResetDeliveryException(String message) {
        super(message);
    }

    public PasswordResetDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
