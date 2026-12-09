package com.yoshin.alert.service.rules;

import com.yoshin.alert.service.AlertThresholds;
import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.patient.domain.Patient;
import java.time.Instant;
import java.util.List;

/**
 * Everything a rule may look at, loaded once per evaluation so rules stay pure and easy to unit-test.
 *
 * @param triggeringCheckIn the new check-in for {@link RuleTrigger#CHECK_IN}, otherwise {@code null}
 * @param recentCheckIns    check-ins of the last few weeks, oldest first (includes the triggering one)
 * @param lastCheckInAt     time of the latest check-in ever, {@code null} if none
 * @param recentDoses       due doses, most recent first
 */
public record RuleContext(Patient patient, AlertThresholds thresholds, Instant now, CheckIn triggeringCheckIn,
                          List<CheckIn> recentCheckIns, Instant lastCheckInAt, List<DoseSlot> recentDoses) {}
