package com.yoshin.common.error;

/** Credentials or refresh token rejected. Maps to 401. Keep messages generic: never say which part was wrong. */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
