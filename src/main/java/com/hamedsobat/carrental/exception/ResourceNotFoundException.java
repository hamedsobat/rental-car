package com.hamedsobat.carrental.exception;

import org.springframework.http.HttpStatus;

public final class ResourceNotFoundException extends BusinessException {
    public ResourceNotFoundException() {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", "The requested resource was not found");
    }
}
