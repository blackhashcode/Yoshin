package com.yoshin.alert.repository;

import com.yoshin.alert.domain.AlertRecipient;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRecipientRepository extends JpaRepository<AlertRecipient, UUID> {

    List<AlertRecipient> findByAlertId(UUID alertId);

    List<AlertRecipient> findByUserIdAndReadAtIsNull(UUID userId);

    Optional<AlertRecipient> findByAlertIdAndUserId(UUID alertId, UUID userId);
}
