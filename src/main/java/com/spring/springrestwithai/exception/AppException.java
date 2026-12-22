package com.spring.springrestwithai.exception;

import org.springframework.http.HttpStatus;

import java.io.Serial;

/**
 * Base class for business exceptions; {@link GlobalExceptionHandler} maps {@link #getStatus()} to the response.
 */
public class AppException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final HttpStatus status;

    public AppException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
