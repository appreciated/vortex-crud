package com.github.appreciated.vortex_forge.core.service.api;

import java.util.Map;

/** A request that a resource rejects. API modules translate it to their protocol. */
public class ApiResourceException extends RuntimeException {

    public enum Code {
        NOT_FOUND,
        FORBIDDEN,
        UNSUPPORTED,
        INVALID,
        CONFLICT
    }

    private final Code code;
    private final Map<String, String> fieldErrors;

    public ApiResourceException(Code code, String message) {
        this(code, message, Map.of());
    }

    public ApiResourceException(Code code, String message, Map<String, String> fieldErrors) {
        super(message);
        this.code = code;
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public Code code() {
        return code;
    }

    /** Messages by public field name. */
    public Map<String, String> fieldErrors() {
        return fieldErrors;
    }
}
