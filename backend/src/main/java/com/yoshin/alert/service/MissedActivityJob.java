package com.yoshin.alert.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Periodic run of the scheduled rules. Disable with {@code yoshin.alerts.scheduler.enabled=false} (tests do).
 * Prototype: every instance runs it; deduplication prevents duplicate alerts, but add a lock (e.g. ShedLock)
 * before running several instances.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "yoshin.alerts.scheduler.enabled", havingValue = "true", matchIfMissing = true)
class MissedActivityJob {

    private final ScheduledAlertService service;

    MissedActivityJob(ScheduledAlertService service) {
        this.service = service;
    }

    @Scheduled(cron = "${yoshin.alerts.scheduler.cron:0 */15 * * * *}")
    void run() {
        service.evaluateAllPatients();
    }
}
