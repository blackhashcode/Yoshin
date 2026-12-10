package com.yoshin.app.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.yoshin.app.data.repository.SyncOutcome
import com.yoshin.app.data.repository.SyncRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyncWorkerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val repository = mockk<SyncRepository>()

    private fun worker(attempt: Int = 0) = TestListenableWorkerBuilder<SyncWorker>(context)
        .setRunAttemptCount(attempt)
        .setWorkerFactory(object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                SyncWorker(appContext, workerParameters, repository)
        })
        .build()

    @Test fun `success ends the work`() = runTest {
        coEvery { repository.sync() } returns SyncOutcome.Success
        assertEquals(ListenableWorker.Result.success(), worker().doWork())
    }

    @Test fun `network trouble retries with backoff`() = runTest {
        coEvery { repository.sync() } returns SyncOutcome.Retry("timeout")
        assertEquals(ListenableWorker.Result.retry(), worker().doWork())
    }

    @Test fun `gives up after the maximum number of attempts`() = runTest {
        coEvery { repository.sync() } returns SyncOutcome.Retry("timeout")
        assertEquals(ListenableWorker.Result.failure(), worker(attempt = SyncWorker.MAX_ATTEMPTS).doWork())
    }

    @Test fun `signed out or unusable response does not retry`() = runTest {
        coEvery { repository.sync() } returns SyncOutcome.SignedOut
        assertEquals(ListenableWorker.Result.failure(), worker().doWork())
        coEvery { repository.sync() } returns SyncOutcome.Failed("HTTP 400")
        assertEquals(ListenableWorker.Result.failure(), worker().doWork())
    }

    @Test fun `sync now waits for a network and is periodic as well`() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        val workManager = WorkManager.getInstance(context)
        val scheduler = SyncScheduler(workManager)

        scheduler.syncNow()
        scheduler.schedulePeriodic()

        val oneTime = workManager.getWorkInfosForUniqueWork(SyncScheduler.ONE_TIME).get().single()
        assertEquals(NetworkType.CONNECTED, oneTime.constraints.requiredNetworkType)
        val periodic = workManager.getWorkInfosForUniqueWork(SyncScheduler.PERIODIC).get().single()
        assertEquals(NetworkType.CONNECTED, periodic.constraints.requiredNetworkType)
        assertEquals(SyncScheduler.PERIOD.toMillis(), periodic.periodicityInfo?.repeatIntervalMillis)

        scheduler.cancelAll()
        assertEquals(true, workManager.getWorkInfosForUniqueWork(SyncScheduler.ONE_TIME).get().single().state.isFinished)
    }

}
