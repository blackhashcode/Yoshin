package com.yoshin.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yoshin.app.data.local.CheckInDao
import com.yoshin.app.data.local.PatientDao
import com.yoshin.app.data.repository.AuthRepository
import com.yoshin.app.data.session.SessionStore
import com.yoshin.app.domain.SyncOverview
import com.yoshin.app.domain.SyncStatus
import com.yoshin.app.sync.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class HomeUiState(
    val loading: Boolean = true,
    val name: String? = null,
    /** The latest check-in today (patient's timezone), or null if none yet. */
    val checkedInTodayAt: Instant? = null,
    val sync: SyncOverview = SyncOverview(0, 0, running = false, waitingForNetwork = false, lastSyncedAt = null, lastError = null),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    patientDao: PatientDao,
    checkInDao: CheckInDao,
    sessionStore: SessionStore,
    private val syncScheduler: SyncScheduler,
    private val authRepository: AuthRepository,
    private val clock: Clock,
) : ViewModel() {

    private val counts = combine(
        checkInDao.observeCount(SyncStatus.PENDING),
        checkInDao.observeCount(SyncStatus.REJECTED),
    ) { pending, rejected -> pending to rejected }

    val state: StateFlow<HomeUiState> = combine(
        combine(patientDao.observe(), sessionStore.session) { patient, session ->
            patient to (patient?.displayName ?: session?.displayName)
        },
        checkInDao.observeLatest(),
        counts,
        syncScheduler.state,
        sessionStore.syncMarks,
    ) { (patient, name), latest, (pending, rejected), work, marks ->
        val zone = patient?.timezone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
        val today = clock.instant().atZone(zone).toLocalDate()
        HomeUiState(
            loading = false,
            name = name,
            checkedInTodayAt = latest?.checkedInAt?.takeIf { it.atZone(zone).toLocalDate() == today },
            sync = SyncOverview(
                pendingCount = pending,
                rejectedCount = rejected,
                running = work.running,
                waitingForNetwork = work.waitingForNetwork && !work.running,
                lastSyncedAt = marks.lastSyncedAt,
                lastError = marks.lastError,
            ),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun syncNow() = syncScheduler.syncNow()

    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }
}
