package com.spring.springrestwithai.exception;

import org.springframework.http.HttpStatus;

import java.io.Serial;

public class InvalidRequestException extends AppException {

    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidRequestException(String message) {
        super(message, HttpStatus.BAD_REQUEST);
    }
}
