package com.warzation.application.account;

/** Muitas senhas erradas seguidas no mesmo e-mail (429); vale de novo depois de {@code retryAfterSeconds}. */
public class TooManyAttemptsException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyAttemptsException(String message, long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
