package com.hamedsobat.carrental.exception;

import org.springframework.http.HttpStatus;

public final class ForbiddenOperationException extends BusinessException {
    public ForbiddenOperationException() {
        super(HttpStatus.FORBIDDEN, "FORBIDDEN", "Operator access is required");
    }
}
