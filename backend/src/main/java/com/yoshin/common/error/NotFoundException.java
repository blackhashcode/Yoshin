package com.yoshin.common.error;

/** Thrown when a resource does not exist or the caller may not know it exists. Maps to 404. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String resource, Object id) {
        super(resource + " " + id + " not found");
    }
}
