package com.yoshin.common.error;

/** Thrown when a request conflicts with current state (e.g. duplicate phone number). Maps to 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
