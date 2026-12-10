package com.yoshin.app.ui.checkin

import com.yoshin.app.data.repository.CheckInRepository
import com.yoshin.app.domain.CheckInAnswers
import com.yoshin.app.domain.EmergencyRule
import com.yoshin.app.domain.SymptomLevel
import com.yoshin.app.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CheckInViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val saved = slot<CheckInAnswers>()
    private val repository = mockk<CheckInRepository> { coEvery { save(capture(saved)) } returns "id-1" }
    private val vm = CheckInViewModel(repository)

    private fun answerSymptoms(chestPain: Boolean = false) {
        vm.answerPain(3)
        vm.answerBreathlessness(SymptomLevel.MILD)
        vm.answerFatigue(SymptomLevel.NONE)
        vm.answerChestPain(chestPain)
    }

    @Test fun `questions come one at a time in order`() {
        assertEquals(CheckInStep.PAIN, vm.state.value.step)
        vm.answerPain(3)
        assertEquals(CheckInStep.BREATHLESSNESS, vm.state.value.step)
        vm.answerBreathlessness(SymptomLevel.MILD)
        assertEquals(CheckInStep.FATIGUE, vm.state.value.step)
        vm.answerFatigue(SymptomLevel.NONE)
        assertEquals(CheckInStep.CHEST_PAIN, vm.state.value.step)
        vm.answerChestPain(false)
        assertEquals(CheckInStep.HEART_RATE, vm.state.value.step)
        coVerify(exactly = 0) { repository.save(any()) } // nothing saved until the end
    }

    @Test fun `full check-in with vitals is saved to the repository`() {
        answerSymptoms()
        vm.onHeartRateChange("78")
        vm.confirmHeartRate()
        vm.onSystolicChange("128")
        vm.onDiastolicChange("82")
        vm.confirmBloodPressure()
        assertEquals(CheckInStep.REVIEW, vm.state.value.step)

        vm.submit()

        assertEquals(CheckInOutcome.SAVED, vm.state.value.outcome)
        assertEquals(CheckInAnswers(3, SymptomLevel.MILD, SymptomLevel.NONE, false, 78, 128, 82, null), saved.captured)
    }

    @Test fun `vitals can be skipped`() {
        answerSymptoms()
        vm.skipHeartRate()
        vm.skipBloodPressure()
        vm.submit()
        assertNull(saved.captured.heartRate)
        assertNull(saved.captured.systolic)
        assertNull(saved.captured.diastolic)
    }

    @Test fun `out-of-range heart rate is refused with the server's limits`() {
        answerSymptoms()
        vm.onHeartRateChange("300")
        vm.confirmHeartRate()
        assertEquals(VitalsError.HEART_RATE_RANGE, vm.state.value.vitalsError)
        assertEquals(CheckInStep.HEART_RATE, vm.state.value.step)
        vm.onHeartRateChange("250")
        assertNull(vm.state.value.vitalsError)
        vm.confirmHeartRate()
        assertEquals(CheckInStep.BLOOD_PRESSURE, vm.state.value.step)
    }

    @Test fun `blood pressure needs both numbers and top above bottom`() {
        answerSymptoms()
        vm.skipHeartRate()
        vm.onSystolicChange("120")
        vm.confirmBloodPressure()
        assertEquals(VitalsError.BP_INCOMPLETE, vm.state.value.vitalsError)
        vm.onDiastolicChange("130")
        vm.confirmBloodPressure()
        assertEquals(VitalsError.BP_ORDER, vm.state.value.vitalsError)
        vm.onSystolicChange("40")
        vm.confirmBloodPressure()
        assertEquals(VitalsError.SYSTOLIC_RANGE, vm.state.value.vitalsError)
    }

    @Test fun `non-digits are dropped from number fields`() {
        vm.onHeartRateChange("7a8!9 0")
        assertEquals("789", vm.state.value.heartRate)
    }

    @Test fun `severe breathlessness saves at once and ends in an emergency`() {
        vm.answerPain(5)
        vm.answerBreathlessness(SymptomLevel.SEVERE)

        assertEquals(CheckInOutcome.EMERGENCY, vm.state.value.outcome)
        val answers = saved.captured
        assertEquals(5, answers.pain)
        assertEquals(SymptomLevel.SEVERE, answers.breathlessness)
        assertEquals(SymptomLevel.NONE, answers.fatigue)
        assertFalse(answers.chestPain)
        assertEquals(EmergencyRule.NOT_ASKED_NOTE, answers.notes)
    }

    @Test fun `chest pain saves at once without the not-asked note`() {
        answerSymptoms(chestPain = true)
        assertEquals(CheckInOutcome.EMERGENCY, vm.state.value.outcome)
        assertTrue(saved.captured.chestPain)
        assertNull(saved.captured.notes)
        coVerify(exactly = 1) { repository.save(any()) }
    }

    @Test fun `back walks to the previous question and stops at the first`() {
        vm.answerPain(2)
        vm.answerBreathlessness(SymptomLevel.NONE)
        assertTrue(vm.back())
        assertEquals(CheckInStep.BREATHLESSNESS, vm.state.value.step)
        assertTrue(vm.back())
        assertFalse(vm.back())
        assertEquals(2, vm.state.value.pain) // answers are kept
    }

    @Test fun `submit twice saves once`() {
        answerSymptoms()
        vm.skipHeartRate()
        vm.skipBloodPressure()
        vm.submit()
        vm.submit()
        coVerify(exactly = 1) { repository.save(any()) }
    }

    @Test fun `a failed local save can be retried`() {
        coEvery { repository.save(any()) } throws IllegalStateException("disk full") andThen "id-2"
        answerSymptoms()
        vm.skipHeartRate()
        vm.skipBloodPressure()
        vm.submit()
        assertTrue(vm.state.value.saveFailed)
        assertNull(vm.state.value.outcome)
        vm.retrySave()
        assertEquals(CheckInOutcome.SAVED, vm.state.value.outcome)
    }

    @Test fun `an emergency still opens the call screen if the save fails`() {
        coEvery { repository.save(any()) } throws IllegalStateException("disk full")
        vm.answerPain(1)
        vm.answerBreathlessness(SymptomLevel.SEVERE)
        assertEquals(CheckInOutcome.EMERGENCY, vm.state.value.outcome)
        assertTrue(vm.state.value.saveFailed)
    }
}
