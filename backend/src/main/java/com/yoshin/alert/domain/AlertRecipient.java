package com.yoshin.alert.domain;

import com.yoshin.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "alert_recipient")
public class AlertRecipient extends BaseEntity {

    @Column(name = "alert_id", nullable = false)
    private UUID alertId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliveryChannel channel = DeliveryChannel.IN_APP;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "read_at")
    private Instant readAt;

    protected AlertRecipient() {}

    public AlertRecipient(UUID alertId, UUID userId, DeliveryChannel channel) {
        this.alertId = alertId;
        this.userId = userId;
        this.channel = channel;
    }

    public void markDelivered(Instant now) {
        if (deliveredAt == null) {
            deliveredAt = now;
        }
    }

    public void markRead(Instant now) {
        if (readAt == null) {
            readAt = now;
        }
        markDelivered(now);
    }

    public UUID getAlertId() { return alertId; }
    public UUID getUserId() { return userId; }
    public DeliveryChannel getChannel() { return channel; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public Instant getReadAt() { return readAt; }
}
