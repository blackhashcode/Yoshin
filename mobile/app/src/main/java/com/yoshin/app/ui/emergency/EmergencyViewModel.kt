package com.yoshin.app.ui.emergency

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yoshin.app.BuildConfig
import com.yoshin.app.data.local.PatientDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class EmergencyUiState(
    /** National emergency number (from the build). Always shown. */
    val emergencyNumber: String,
    /** The patient's own emergency contact from their profile, if different from the national number. */
    val personalNumber: String?,
)

/** Reads only local data: the screen must work with no network and even before sign-in. */
@HiltViewModel
class EmergencyViewModel @Inject constructor(patientDao: PatientDao) : ViewModel() {
    private val national = BuildConfig.EMERGENCY_NUMBER

    val state: StateFlow<EmergencyUiState> = patientDao.observe()
        .map { patient -> EmergencyUiState(national, patient?.emergencyPhone?.takeIf { it.isNotBlank() && it != national }) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, EmergencyUiState(national, null))
}
