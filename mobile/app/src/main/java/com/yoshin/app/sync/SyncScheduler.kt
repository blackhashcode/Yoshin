package com.yoshin.app.sync

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

/** State of the one-off sync work, for the home screen's sync indicator. */
data class SyncWorkState(val running: Boolean, val waitingForNetwork: Boolean)

/**
 * Schedules [SyncWorker]. Work waits for a network connection, so a sync requested offline runs
 * as soon as connectivity returns; failures retry with exponential backoff.
 */
@Singleton
class SyncScheduler @Inject constructor(private val workManager: WorkManager) {

    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Runs a sync soon; if one is running, another runs after it (so new records are not missed). */
    fun syncNow() {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(online)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF)
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork(ONE_TIME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /** Pulls clinician changes (profile, plan) regularly even when the patient adds nothing. */
    fun schedulePeriodic() {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(PERIOD)
            .setConstraints(online)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF)
            .addTag(TAG)
            .build()
        workManager.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancelAll() {
        workManager.cancelAllWorkByTag(TAG)
    }

    val state: Flow<SyncWorkState> = workManager.getWorkInfosForUniqueWorkFlow(ONE_TIME).map { infos ->
        val active = infos.filter { !it.state.isFinished }
        SyncWorkState(
            running = active.any { it.state == WorkInfo.State.RUNNING },
            waitingForNetwork = active.any { it.state == WorkInfo.State.ENQUEUED },
        )
    }

    companion object {
        const val ONE_TIME = "sync-now"
        const val PERIODIC = "sync-periodic"
        const val TAG = "yoshin-sync"
        val BACKOFF: Duration = Duration.ofSeconds(30)
        val PERIOD: Duration = Duration.ofHours(1)
    }
}
