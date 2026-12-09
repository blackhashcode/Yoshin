package com.yoshin.common.web;

/**
 * Result of an idempotent create: {@code created} is {@code false} when the record already existed
 * (controllers answer 200 instead of 201).
 */
public record Upsert<T>(T body, boolean created) {}
