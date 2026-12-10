package com.yoshin.app.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.yoshin.app.data.repository.SyncOutcome
import com.yoshin.app.data.repository.SyncRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Pushes pending records, then pulls changes. Retries with backoff on network or server errors. */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val syncRepository: SyncRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = when (syncRepository.sync()) {
        SyncOutcome.Success -> Result.success()
        is SyncOutcome.Retry -> if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        SyncOutcome.SignedOut, is SyncOutcome.Failed -> Result.failure()
    }

    companion object {
        const val MAX_ATTEMPTS = 10
    }
}
