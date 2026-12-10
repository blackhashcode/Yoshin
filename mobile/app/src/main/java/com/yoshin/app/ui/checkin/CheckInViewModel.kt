package com.yoshin.app.ui.checkin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yoshin.app.data.repository.CheckInRepository
import com.yoshin.app.domain.CheckInAnswers
import com.yoshin.app.domain.EmergencyRule
import com.yoshin.app.domain.SymptomLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One question per screen, in this order. Heart rate and blood pressure can be skipped. */
enum class CheckInStep { PAIN, BREATHLESSNESS, FATIGUE, CHEST_PAIN, HEART_RATE, BLOOD_PRESSURE, REVIEW }

enum class VitalsError { HEART_RATE_RANGE, SYSTOLIC_RANGE, DIASTOLIC_RANGE, BP_INCOMPLETE, BP_ORDER }

/** How the flow ended. EMERGENCY opens the emergency screen; the check-in is already saved. */
enum class CheckInOutcome { SAVED, EMERGENCY }

data class CheckInUiState(
    val step: CheckInStep = CheckInStep.PAIN,
    val pain: Int? = null,
    val breathlessness: SymptomLevel? = null,
    val fatigue: SymptomLevel? = null,
    val chestPain: Boolean? = null,
    val heartRate: String = "",
    val systolic: String = "",
    val diastolic: String = "",
    val vitalsError: VitalsError? = null,
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
    val outcome: CheckInOutcome? = null,
) {
    val stepNumber: Int get() = step.ordinal + 1
    val stepCount: Int get() = CheckInStep.entries.size
}

/**
 * Daily check-in. Answers are kept here until the end, then saved to Room (never sent straight to
 * the API). Severe breathlessness or chest pain saves at once and ends the flow in an emergency:
 * questions not asked yet get their mildest value and the note [EmergencyRule.NOT_ASKED_NOTE].
 */
@HiltViewModel
class CheckInViewModel @Inject constructor(private val repository: CheckInRepository) : ViewModel() {

    private val _state = MutableStateFlow(CheckInUiState())
    val state: StateFlow<CheckInUiState> = _state.asStateFlow()

    fun answerPain(value: Int) {
        require(value in 0..10)
        _state.update { it.copy(pain = value, step = CheckInStep.BREATHLESSNESS) }
    }

    fun answerBreathlessness(level: SymptomLevel) {
        _state.update { it.copy(breathlessness = level) }
        if (EmergencyRule.isEmergency(level, chestPain = null)) {
            saveEmergency()
        } else {
            _state.update { it.copy(step = CheckInStep.FATIGUE) }
        }
    }

    fun answerFatigue(level: SymptomLevel) {
        _state.update { it.copy(fatigue = level, step = CheckInStep.CHEST_PAIN) }
    }

    fun answerChestPain(present: Boolean) {
        _state.update { it.copy(chestPain = present) }
        if (EmergencyRule.isEmergency(_state.value.breathlessness, present)) {
            saveEmergency()
        } else {
            _state.update { it.copy(step = CheckInStep.HEART_RATE) }
        }
    }

    fun onHeartRateChange(value: String) =
        _state.update { it.copy(heartRate = value.digits(3), vitalsError = null) }

    fun onSystolicChange(value: String) =
        _state.update { it.copy(systolic = value.digits(3), vitalsError = null) }

    fun onDiastolicChange(value: String) =
        _state.update { it.copy(diastolic = value.digits(3), vitalsError = null) }

    /** Next on the heart-rate screen; an empty field means "skip". */
    fun confirmHeartRate() {
        val hr = _state.value.heartRate.toIntOrNull()
        if (hr != null && hr !in HEART_RATE) {
            _state.update { it.copy(vitalsError = VitalsError.HEART_RATE_RANGE) }
            return
        }
        _state.update { it.copy(step = CheckInStep.BLOOD_PRESSURE, vitalsError = null) }
    }

    fun skipHeartRate() = _state.update { it.copy(heartRate = "", vitalsError = null, step = CheckInStep.BLOOD_PRESSURE) }

    /** Next on the blood-pressure screen; both empty means "skip". */
    fun confirmBloodPressure() {
        val s = _state.value
        val sys = s.systolic.toIntOrNull()
        val dia = s.diastolic.toIntOrNull()
        val error = when {
            sys == null && dia == null -> null
            sys == null || dia == null -> VitalsError.BP_INCOMPLETE
            sys !in SYSTOLIC -> VitalsError.SYSTOLIC_RANGE
            dia !in DIASTOLIC -> VitalsError.DIASTOLIC_RANGE
            sys <= dia -> VitalsError.BP_ORDER
            else -> null
        }
        _state.update { if (error != null) it.copy(vitalsError = error) else it.copy(vitalsError = null, step = CheckInStep.REVIEW) }
    }

    fun skipBloodPressure() =
        _state.update { it.copy(systolic = "", diastolic = "", vitalsError = null, step = CheckInStep.REVIEW) }

    /** Goes back one question. Returns false on the first question (the screen then closes). */
    fun back(): Boolean {
        val s = _state.value
        if (s.saving || s.outcome != null || s.step == CheckInStep.PAIN) return false
        _state.update { it.copy(step = CheckInStep.entries[s.step.ordinal - 1], vitalsError = null, saveFailed = false) }
        return true
    }

    fun submit() {
        val s = _state.value
        val answers = CheckInAnswers(
            pain = s.pain ?: return,
            breathlessness = s.breathlessness ?: return,
            fatigue = s.fatigue ?: return,
            chestPain = s.chestPain ?: return,
            heartRate = s.heartRate.toIntOrNull(),
            systolic = s.systolic.toIntOrNull(),
            diastolic = s.diastolic.toIntOrNull(),
        )
        save(answers, CheckInOutcome.SAVED)
    }

    private fun saveEmergency() {
        val s = _state.value
        val notAsked = s.fatigue == null || s.chestPain == null
        save(
            CheckInAnswers(
                pain = s.pain ?: 0,
                breathlessness = s.breathlessness ?: SymptomLevel.NONE,
                fatigue = s.fatigue ?: SymptomLevel.NONE,
                chestPain = s.chestPain ?: false,
                notes = if (notAsked) EmergencyRule.NOT_ASKED_NOTE else null,
            ),
            CheckInOutcome.EMERGENCY,
        )
    }

    /** Retry after a failed local save (very unlikely: full storage). */
    fun retrySave() {
        val s = _state.value
        if (EmergencyRule.isEmergency(s.breathlessness, s.chestPain)) saveEmergency() else submit()
    }

    private fun save(answers: CheckInAnswers, outcome: CheckInOutcome) {
        if (_state.value.saving || _state.value.outcome != null) return
        _state.update { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            val result = runCatching { repository.save(answers) }
            _state.update {
                if (result.isSuccess) it.copy(saving = false, outcome = outcome)
                // An emergency still opens the call screen even if storage failed.
                else it.copy(saving = false, saveFailed = true, outcome = if (outcome == CheckInOutcome.EMERGENCY) outcome else null)
            }
        }
    }

    private fun String.digits(max: Int) = filter(Char::isDigit).take(max)

    companion object {
        val HEART_RATE = 20..250
        val SYSTOLIC = 50..300
        val DIASTOLIC = 20..200
    }
}
