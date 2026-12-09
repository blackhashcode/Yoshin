package com.yoshin.alert.service;

import com.yoshin.alert.service.rules.RuleTrigger;
import com.yoshin.patient.domain.Patient;
import com.yoshin.patient.repository.PatientRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Evaluates the {@link RuleTrigger#SCHEDULED} rules (missed check-ins, missed doses) for every patient,
 * one transaction per patient so one failure does not stop the rest.
 */
@Service
public class ScheduledAlertService {

    private static final Logger log = LoggerFactory.getLogger(ScheduledAlertService.class);
    private static final int PAGE_SIZE = 100;

    private final PatientRepository patients;
    private final AlertEngine engine;
    private final TransactionTemplate tx;

    public ScheduledAlertService(PatientRepository patients, AlertEngine engine, TransactionTemplate tx) {
        this.patients = patients;
        this.engine = engine;
        this.tx = tx;
    }

    /** @return number of alerts raised */
    public int evaluateAllPatients() {
        int raised = 0;
        int failed = 0;
        Page<Patient> page;
        int pageNo = 0;
        do {
            page = patients.findByDeletedAtIsNull(PageRequest.of(pageNo++, PAGE_SIZE, Sort.by("id")));
            for (Patient p : page) {
                try {
                    raised += evaluate(p.getId());
                } catch (RuntimeException e) {
                    failed++;
                    log.error("Scheduled alert evaluation failed for patient {}", p.getId(), e);
                }
            }
        } while (page.hasNext());
        log.info("Scheduled alert run: {} alerts raised, {} patients failed", raised, failed);
        return raised;
    }

    public int evaluate(UUID patientId) {
        Integer n = tx.execute(status -> patients.findById(patientId)
                .filter(p -> !p.isDeleted())
                .map(p -> engine.evaluate(p, RuleTrigger.SCHEDULED, null).raised().size())
                .orElse(0));
        return n == null ? 0 : n;
    }
}
