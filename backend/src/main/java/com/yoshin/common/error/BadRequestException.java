package com.yoshin.common.error;

/** Request is well-formed JSON but not acceptable (e.g. a timestamp in the future). Maps to 400. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
