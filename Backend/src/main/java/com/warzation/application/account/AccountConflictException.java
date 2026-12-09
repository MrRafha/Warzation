package com.warzation.application.account;

/** E-mail ou nome já usado por outra conta (409). */
public class AccountConflictException extends RuntimeException {

    private final String code;

    public AccountConflictException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
