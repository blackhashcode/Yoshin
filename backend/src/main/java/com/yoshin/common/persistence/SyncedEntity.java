package com.yoshin.common.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import java.util.UUID;

/** Base for tables marked [sync] in docs/data-model.md: adds the {@code deleted_at} soft delete. */
@MappedSuperclass
public abstract class SyncedEntity extends BaseEntity {

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected SyncedEntity() {
        super();
    }

    protected SyncedEntity(UUID id) {
        super(id);
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public void softDelete(Instant at) {
        if (deletedAt == null) {
            deletedAt = at;
        }
    }
}
