package com.yoshin.app.data.repository

import com.yoshin.app.data.local.CheckInDao
import com.yoshin.app.data.local.CheckInEntity
import com.yoshin.app.domain.CheckInAnswers
import com.yoshin.app.domain.SyncStatus
import com.yoshin.app.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Check-ins are saved to Room first (offline-first) and sent by the sync worker. */
@Singleton
class CheckInRepository @Inject constructor(
    private val dao: CheckInDao,
    private val syncScheduler: SyncScheduler,
    private val clock: Clock,
) {
    val latest: Flow<CheckInEntity?> = dao.observeLatest()

    /** Stores the check-in with a device-made UUID and asks for a sync; returns its id. */
    suspend fun save(answers: CheckInAnswers): String {
        val id = UUID.randomUUID().toString()
        dao.insert(
            CheckInEntity(
                id = id,
                checkedInAt = clock.instant(),
                pain = answers.pain,
                breathlessness = answers.breathlessness,
                fatigue = answers.fatigue,
                heartRate = answers.heartRate,
                systolic = answers.systolic,
                diastolic = answers.diastolic,
                chestPain = answers.chestPain,
                notes = answers.notes,
                syncStatus = SyncStatus.PENDING,
            ),
        )
        syncScheduler.syncNow()
        return id
    }
}
