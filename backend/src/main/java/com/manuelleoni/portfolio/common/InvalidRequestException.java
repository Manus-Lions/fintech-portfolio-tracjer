package com.manuelleoni.portfolio.common;

/**
 * Thrown when request parameters are individually valid but inconsistent with each other, such as
 * a date range that ends before it starts. Mapped to HTTP 400.
 */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
