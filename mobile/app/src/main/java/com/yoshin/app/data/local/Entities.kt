package com.yoshin.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.yoshin.app.domain.SymptomLevel
import com.yoshin.app.domain.SyncStatus
import java.time.Instant
import java.time.LocalDate

/**
 * A daily check-in. Created on the device with a UUID and [SyncStatus.PENDING]; the server copy that
 * comes back from /sync/pull marks it [SyncStatus.SYNCED]. Check-ins are append-only.
 */
@Entity(tableName = "check_in", indices = [Index("syncStatus"), Index("checkedInAt")])
data class CheckInEntity(
    @PrimaryKey val id: String,
    val checkedInAt: Instant,
    val pain: Int,
    val breathlessness: SymptomLevel,
    val fatigue: SymptomLevel,
    val heartRate: Int?,
    val systolic: Int?,
    val diastolic: Int?,
    val chestPain: Boolean,
    val notes: String?,
    val syncStatus: SyncStatus,
    /** Server's reason when a push was rejected. */
    val syncError: String? = null,
)

/** The signed-in patient's profile, as last pulled from the server (server wins). */
@Entity(tableName = "patient")
data class PatientEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val surgeryType: String?,
    val surgeryDate: LocalDate?,
    val emergencyPhone: String?,
    val timezone: String?,
    val assignedClinicianName: String?,
    val updatedAt: Instant,
)
