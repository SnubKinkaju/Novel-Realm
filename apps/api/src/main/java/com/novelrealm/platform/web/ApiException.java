package com.novelrealm.platform.web;

import java.util.Map;
import java.util.Set;

import org.springframework.web.ErrorResponseException;

public class ApiException extends ErrorResponseException {

    private final ErrorKind code;
    private final Map<String, ?> args;

    public ApiException(ErrorKind code) {
        this(code, Map.of());
    }

    public ApiException(ErrorKind code, Map<String, ?> args) {
        super(code.status());

        if (!args.keySet().equals(Set.copyOf(code.args()))) {
            throw new IllegalArgumentException("Expected arguments " + code.args() + " for " + code.name());
        }

        this.code = code;
        this.args = Map.copyOf(args);
    }

    public ErrorKind code() {
        return code;
    }

    public Map<String, ?> args() {
        return args;
    }
}
