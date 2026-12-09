package com.yoshin.alert.domain;

import java.util.Arrays;

/** Threshold keys stored in {@code alert_setting.key}. The DB value is the camelCase name from the docs. */
public enum AlertSettingKey {
    MISSED_CHECKIN_HOURS("missedCheckinHours"),
    MISSED_DOSES_IN_ROW("missedDosesInRow"),
    WORSENING_DAYS("worseningDays"),
    SYSTOLIC_MAX("systolicMax"),
    SYSTOLIC_MIN("systolicMin"),
    HEART_RATE_MAX("heartRateMax"),
    HEART_RATE_MIN("heartRateMin");

    private final String dbKey;

    AlertSettingKey(String dbKey) {
        this.dbKey = dbKey;
    }

    public String dbKey() {
        return dbKey;
    }

    public static AlertSettingKey fromDbKey(String dbKey) {
        return Arrays.stream(values())
                .filter(k -> k.dbKey.equals(dbKey))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown alert setting key: " + dbKey));
    }
}
