package com.yoshin.alert.repository;

import com.yoshin.alert.domain.AlertRecipient;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlertRecipientRepository extends JpaRepository<AlertRecipient, UUID> {

    List<AlertRecipient> findByAlertId(UUID alertId);

    List<AlertRecipient> findByUserIdAndReadAtIsNull(UUID userId);

    Optional<AlertRecipient> findByAlertIdAndUserId(UUID alertId, UUID userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update AlertRecipient r set r.deliveredAt = :now, r.updatedAt = :now "
            + "where r.userId = :userId and r.alertId in :alertIds and r.deliveredAt is null")
    int markDelivered(@Param("userId") UUID userId, @Param("alertIds") Collection<UUID> alertIds,
                      @Param("now") Instant now);
}
