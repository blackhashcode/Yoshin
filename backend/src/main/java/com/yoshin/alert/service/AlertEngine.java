package com.yoshin.alert.service;

import com.yoshin.alert.domain.Alert;
import com.yoshin.alert.domain.AlertRecipient;
import com.yoshin.alert.domain.AlertStatus;
import com.yoshin.alert.domain.DeliveryChannel;
import com.yoshin.alert.repository.AlertRecipientRepository;
import com.yoshin.alert.repository.AlertRepository;
import com.yoshin.alert.service.rules.AlertCandidate;
import com.yoshin.alert.service.rules.AlertRule;
import com.yoshin.alert.service.rules.RuleContext;
import com.yoshin.alert.service.rules.RuleTrigger;
import com.yoshin.checkin.domain.CheckIn;
import com.yoshin.clinician.domain.Clinician;
import com.yoshin.clinician.repository.ClinicianRepository;
import com.yoshin.patient.domain.FamilyContact;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.domain.RiskLevel;
import com.yoshin.patient.repository.FamilyContactRepository;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Runs every {@link AlertRule} registered for a trigger, stores the alerts that survive deduplication,
 * addresses them to the patient, the assigned clinician and linked family members, then recalculates the
 * patient's risk level.
 */
@Service
public class AlertEngine {

    public record Result(List<Alert> raised, RiskLevel riskLevel) {}

    private static final Logger log = LoggerFactory.getLogger(AlertEngine.class);
    private static final List<AlertStatus> ACTIVE = List.of(AlertStatus.OPEN, AlertStatus.ACKNOWLEDGED);

    private final List<AlertRule> rules;
    private final RuleContextFactory contexts;
    private final AlertRepository alerts;
    private final AlertRecipientRepository recipients;
    private final ClinicianRepository clinicians;
    private final FamilyContactRepository familyContacts;
    private final RiskLevelService riskLevels;
    private final ObjectMapper json;
    private final Clock clock;

    public AlertEngine(List<AlertRule> rules, RuleContextFactory contexts, AlertRepository alerts,
                       AlertRecipientRepository recipients, ClinicianRepository clinicians,
                       FamilyContactRepository familyContacts, RiskLevelService riskLevels, ObjectMapper json,
                       Clock clock) {
        this.rules = rules;
        this.contexts = contexts;
        this.alerts = alerts;
        this.recipients = recipients;
        this.clinicians = clinicians;
        this.familyContacts = familyContacts;
        this.riskLevels = riskLevels;
        this.json = json;
        this.clock = clock;
    }

    /** @param checkIn the new check-in for {@link RuleTrigger#CHECK_IN}, otherwise {@code null} */
    @Transactional
    public Result evaluate(Patient patient, RuleTrigger trigger, CheckIn checkIn) {
        RuleContext ctx = contexts.build(patient, trigger, checkIn, clock.instant());
        List<Alert> raised = new ArrayList<>();
        for (AlertRule rule : rules) {
            if (!rule.triggers().contains(trigger)) {
                continue;
            }
            Optional<AlertCandidate> candidate = rule.evaluate(ctx);
            if (candidate.isEmpty()) {
                continue;
            }
            if (rule.dedupeWhileActive() && alerts.existsByPatientIdAndTypeAndStatusInAndDeletedAtIsNull(
                    patient.getId(), rule.type(), ACTIVE)) {
                log.debug("Skipping {} for patient {}: an active alert of this type exists", rule.type(), patient.getId());
                continue;
            }
            raised.add(store(patient, candidate.get()));
        }
        RiskLevel risk = raised.isEmpty() ? patient.getRiskLevel() : riskLevels.recalculate(patient);
        return new Result(raised, risk);
    }

    private Alert store(Patient patient, AlertCandidate c) {
        Alert alert = alerts.save(new Alert(patient.getId(), c.type(), c.severity(), c.messageKey(),
                json.writeValueAsString(c.details()), c.sourceCheckInId()));
        for (UUID userId : recipientUserIds(patient)) {
            recipients.save(new AlertRecipient(alert.getId(), userId, DeliveryChannel.IN_APP));
        }
        log.info("Alert {} {} raised for patient {}", c.type(), c.severity(), patient.getId());
        return alert;
    }

    /** FR-9: the patient, the assigned clinician and linked family members who receive alerts. */
    private Set<UUID> recipientUserIds(Patient patient) {
        Set<UUID> ids = new LinkedHashSet<>();
        ids.add(patient.getUserId());
        if (patient.getAssignedClinicianId() != null) {
            clinicians.findById(patient.getAssignedClinicianId()).map(Clinician::getUserId).ifPresent(ids::add);
        }
        familyContacts.findByPatientIdAndReceivesAlertsIsTrueAndUserIdIsNotNull(patient.getId()).stream()
                .map(FamilyContact::getUserId)
                .forEach(ids::add);
        return ids;
    }
}
