package com.yoshin.app.data.repository

import com.yoshin.app.data.local.CheckInDao
import com.yoshin.app.data.local.CheckInEntity
import com.yoshin.app.data.local.PatientDao
import com.yoshin.app.data.local.PatientEntity
import com.yoshin.app.data.remote.CheckInDto
import com.yoshin.app.data.remote.ChangesDto
import com.yoshin.app.data.remote.PushRequest
import com.yoshin.app.data.remote.YoshinApi
import com.yoshin.app.data.session.SessionStore
import com.yoshin.app.domain.SyncStatus
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SyncOutcome {
    data object Success : SyncOutcome
    /** Network or server trouble: try again later with backoff. */
    data class Retry(val reason: String) : SyncOutcome
    /** No valid session: the user has to sign in again. */
    data object SignedOut : SyncOutcome
    /** A response the app cannot use; retrying will not help. */
    data class Failed(val reason: String) : SyncOutcome
}

/**
 * Push, then pull. Push sends pending check-ins oldest first; each one the server accepted is
 * marked synced and each rejected one keeps the server's reason. Pull applies server changes
 * (server wins) and stores `serverTime` as the next watermark.
 */
@Singleton
class SyncRepository @Inject constructor(
    private val api: YoshinApi,
    private val checkInDao: CheckInDao,
    private val patientDao: PatientDao,
    private val sessionStore: SessionStore,
    private val clock: Clock,
) {
    suspend fun sync(): SyncOutcome {
        if (sessionStore.current() == null) return SyncOutcome.SignedOut
        val outcome = try {
            push()
            pull()
            SyncOutcome.Success
        } catch (e: HttpException) {
            when (e.code()) {
                401 -> SyncOutcome.SignedOut
                408, 429 -> SyncOutcome.Retry("HTTP ${e.code()}")
                in 500..599 -> SyncOutcome.Retry("HTTP ${e.code()}")
                else -> SyncOutcome.Failed("HTTP ${e.code()}")
            }
        } catch (e: IOException) {
            SyncOutcome.Retry(e.message ?: "network error")
        } catch (e: SerializationException) {
            SyncOutcome.Failed("unexpected response")
        }
        when (outcome) {
            is SyncOutcome.Retry -> sessionStore.recordSyncError(outcome.reason)
            is SyncOutcome.Failed -> sessionStore.recordSyncError(outcome.reason)
            else -> Unit
        }
        return outcome
    }

    private suspend fun push() {
        while (true) {
            val batch = checkInDao.pending(BATCH_SIZE)
            if (batch.isEmpty()) return
            val sent = batch.map { it.id }.toSet()
            val response = api.push(PushRequest(checkIns = batch.map { it.toDto() }))
            val accepted = response.accepted.filter { it in sent }
            if (accepted.isNotEmpty()) checkInDao.markSynced(accepted)
            response.rejected.filter { it.id in sent }.forEach { checkInDao.markRejected(it.id, it.reason) }
            // Stop if the server answered for none of them, or this was the last batch.
            if (accepted.isEmpty() && response.rejected.none { it.id in sent }) return
            if (batch.size < BATCH_SIZE) return
        }
    }

    private suspend fun pull() {
        val since = sessionStore.syncMarksNow().watermark
        val response = api.pull(since)
        apply(response.changes)
        sessionStore.recordSync(response.serverTime.toString(), clock.instant())
    }

    private suspend fun apply(changes: ChangesDto) {
        changes.patients.forEach { p ->
            if (p.deletedAt != null) {
                patientDao.delete(p.id)
            } else {
                patientDao.upsert(
                    PatientEntity(
                        id = p.id,
                        displayName = p.displayName,
                        surgeryType = p.surgeryType,
                        surgeryDate = p.surgeryDate,
                        emergencyPhone = p.emergencyPhone,
                        timezone = p.timezone,
                        assignedClinicianName = p.assignedClinicianName,
                        updatedAt = p.updatedAt,
                    ),
                )
            }
        }
        val (deleted, live) = changes.checkIns.partition { it.deletedAt != null }
        if (deleted.isNotEmpty()) checkInDao.deleteAll(deleted.map { it.id })
        if (live.isNotEmpty()) {
            checkInDao.upsertAll(
                live.map {
                    CheckInEntity(
                        id = it.id,
                        checkedInAt = it.checkedInAt,
                        pain = it.pain,
                        breathlessness = it.breathlessness,
                        fatigue = it.fatigue,
                        heartRate = it.heartRate,
                        systolic = it.systolic,
                        diastolic = it.diastolic,
                        chestPain = it.chestPain,
                        notes = it.notes,
                        syncStatus = SyncStatus.SYNCED,
                    )
                },
            )
        }
    }

    companion object {
        /** The server accepts at most 500 items per list. */
        const val BATCH_SIZE = 500
    }
}

private fun CheckInEntity.toDto() = CheckInDto(
    id = id,
    checkedInAt = checkedInAt,
    pain = pain,
    breathlessness = breathlessness,
    fatigue = fatigue,
    heartRate = heartRate,
    systolic = systolic,
    diastolic = diastolic,
    chestPain = chestPain,
    notes = notes,
)
