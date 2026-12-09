package com.yoshin.clinician.repository;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import com.yoshin.clinician.domain.FollowUpTask;
import com.yoshin.clinician.domain.TaskStatus;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FollowUpTaskRepository extends JpaRepository<FollowUpTask, UUID> {

    Page<FollowUpTask> findByClinicianId(UUID clinicianId, Pageable pageable);

    Page<FollowUpTask> findByClinicianIdAndStatus(UUID clinicianId, TaskStatus status, Pageable pageable);

    Page<FollowUpTask> findByPatientId(UUID patientId, Pageable pageable);

    /** A clinician's own tasks, optionally filtered. Null filters match everything. */
    @Query("""
            select t from FollowUpTask t
            where t.clinicianId = :clinicianId
              and (:status is null or t.status = :status)
              and (:patientId is null or t.patientId = :patientId)
            """)
    Page<FollowUpTask> findForClinician(@Param("clinicianId") UUID clinicianId, @Param("status") TaskStatus status,
                                        @Param("patientId") UUID patientId, Pageable pageable);

    long countByClinicianIdAndStatus(UUID clinicianId, TaskStatus status);

    long countByClinicianIdAndStatusAndDueDateBefore(UUID clinicianId, TaskStatus status, LocalDate date);
}
