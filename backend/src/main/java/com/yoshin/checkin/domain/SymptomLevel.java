package com.yoshin.checkin.domain;

/** Breathlessness and fatigue answers, ordered from best to worst. */
public enum SymptomLevel {
    NONE, MILD, SEVERE;

    public boolean isWorseThan(SymptomLevel other) {
        return compareTo(other) > 0;
    }
}
