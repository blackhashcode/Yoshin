package com.yoshin.app.domain

import java.time.Instant

/** Breathlessness and fatigue answers; names match the API. */
enum class SymptomLevel { NONE, MILD, SEVERE }

/** Local sync state of a record created on the device. */
enum class SyncStatus { PENDING, SYNCED, REJECTED }

/** A finished daily check-in as entered on the phone. */
data class CheckInAnswers(
    val pain: Int,
    val breathlessness: SymptomLevel,
    val fatigue: SymptomLevel,
    val chestPain: Boolean,
    val heartRate: Int? = null,
    val systolic: Int? = null,
    val diastolic: Int? = null,
    val notes: String? = null,
)

/** Answers that must open the emergency screen at once (same rule as the server's emergency_flag). */
object EmergencyRule {
    fun isEmergency(breathlessness: SymptomLevel?, chestPain: Boolean?): Boolean =
        breathlessness == SymptomLevel.SEVERE || chestPain == true

    /** Note stored on a check-in saved early because of an emergency answer. */
    const val NOT_ASKED_NOTE = "not asked: emergency"
}

/** What the home screen shows about syncing. */
data class SyncOverview(
    val pendingCount: Int,
    val rejectedCount: Int,
    val running: Boolean,
    val waitingForNetwork: Boolean,
    val lastSyncedAt: Instant?,
    val lastError: String?,
)
