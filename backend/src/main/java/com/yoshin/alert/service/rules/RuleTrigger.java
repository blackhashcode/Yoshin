package com.yoshin.alert.service.rules;

/** When rules are evaluated. */
public enum RuleTrigger {
    /** A new check-in was stored. */
    CHECK_IN,
    /** A dose was logged (taken or missed). */
    MEDICATION_LOG,
    /** The periodic job (missed check-ins, missed doses). */
    SCHEDULED
}
