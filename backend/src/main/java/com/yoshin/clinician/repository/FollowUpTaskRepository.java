package com.yoshin.clinician.repository;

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
}
