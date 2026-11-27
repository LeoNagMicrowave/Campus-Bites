package com.campusbites.service;

/** A friendly session or account restriction that the window can route to authentication. */
public final class AccessDeniedException extends IllegalArgumentException {
    private final String code;

    public AccessDeniedException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() { return code; }
    public String getCode() { return code; }
}
