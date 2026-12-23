package com.syskan.lms.identity.domain;

// A broken identity rule. Each one carries a short code (same codes as P2, e.g.
// CANNOT_DEACTIVATE_SELF) that the REST step will send back in the ApiError body.
public class IdentityException extends RuntimeException {

    public static final String CANNOT_DEACTIVATE_SELF = "CANNOT_DEACTIVATE_SELF";
    public static final String CANNOT_REMOVE_OWN_ADMIN = "CANNOT_REMOVE_OWN_ADMIN";
    public static final String ROLES_REQUIRED = "ROLES_REQUIRED";
    public static final String EMAIL_TAKEN = "EMAIL_TAKEN";
    public static final String INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    public static final String ACCOUNT_LOCKED = "ACCOUNT_LOCKED";
    public static final String ACCOUNT_INACTIVE = "ACCOUNT_INACTIVE";
    public static final String USER_NOT_FOUND = "USER_NOT_FOUND";

    private final String code;

    public IdentityException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
