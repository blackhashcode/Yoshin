package com.yoshin.alert.service;

import com.yoshin.alert.domain.AlertSettingKey;
import java.util.EnumMap;
import java.util.Map;
import java.util.OptionalInt;

/**
 * Effective thresholds for one patient: clinic defaults with the patient's overrides applied.
 * A missing key means "not configured": the rule that needs it does not run (never a hard-coded fallback).
 */
public final class AlertThresholds {

    private final Map<AlertSettingKey, Integer> values;

    public AlertThresholds(Map<AlertSettingKey, Integer> values) {
        this.values = values.isEmpty() ? new EnumMap<>(AlertSettingKey.class) : new EnumMap<>(values);
    }

    public static AlertThresholds of(Map<AlertSettingKey, Integer> values) {
        return new AlertThresholds(values);
    }

    public OptionalInt get(AlertSettingKey key) {
        Integer v = values.get(key);
        return v == null ? OptionalInt.empty() : OptionalInt.of(v);
    }

    @Override
    public String toString() {
        return "AlertThresholds" + values;
    }
}
