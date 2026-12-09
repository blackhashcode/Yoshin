package com.yoshin.clinician.domain;

import com.yoshin.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "follow_up_task")
public class FollowUpTask extends BaseEntity {

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "clinician_id", nullable = false)
    private UUID clinicianId;

    @Column(nullable = false)
    private String title;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskStatus status = TaskStatus.OPEN;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected FollowUpTask() {}

    public FollowUpTask(UUID patientId, UUID clinicianId, String title, LocalDate dueDate) {
        this.patientId = patientId;
        this.clinicianId = clinicianId;
        this.title = title;
        this.dueDate = dueDate;
    }

    public void markDone(Instant now) {
        if (status != TaskStatus.DONE) {
            status = TaskStatus.DONE;
            completedAt = now;
        }
    }

    public void reopen() {
        status = TaskStatus.OPEN;
        completedAt = null;
    }

    public UUID getPatientId() { return patientId; }
    public UUID getClinicianId() { return clinicianId; }
    public String getTitle() { return title; }
    public LocalDate getDueDate() { return dueDate; }
    public TaskStatus getStatus() { return status; }
    public Instant getCompletedAt() { return completedAt; }
    public void setTitle(String title) { this.title = title; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
}
