package com.hamedsobat.carrental.exception;

import org.springframework.http.HttpStatus;

public final class BusinessConflictException extends BusinessException {
    public BusinessConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
