package com.yoshin.common.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

public final class UpsertResponses {

    private UpsertResponses() {}

    /** 201 for a new record, 200 when the same id was sent before. */
    public static <T> ResponseEntity<T> of(Upsert<T> result) {
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.body());
    }
}
