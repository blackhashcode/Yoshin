package com.yoshin.app.ui.checkin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yoshin.app.R
import com.yoshin.app.data.repository.CheckInRepository
import com.yoshin.app.domain.CheckInAnswers
import com.yoshin.app.domain.EmergencyRule
import com.yoshin.app.domain.SymptomLevel
import com.yoshin.app.ui.theme.YoshinTheme
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole check-in flow on screen, with the real view model and a mocked repository. */
@RunWith(AndroidJUnit4::class)
class CheckInFlowTest {
    @get:Rule val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private fun text(id: Int, vararg args: Any) = context.getString(id, *args)

    private val saved = slot<CheckInAnswers>()
    private val repository = mockk<CheckInRepository> { coEvery { save(capture(saved)) } returns "id" }
    private var savedCalled = false
    private var emergencyCalled = false

    private fun launch() {
        val vm = CheckInViewModel(repository)
        compose.setContent {
            YoshinTheme {
                CheckInRoute(onClose = {}, onSaved = { savedCalled = true }, onEmergency = { emergencyCalled = true }, viewModel = vm)
            }
        }
    }

    private fun tap(tag: String) = compose.onNodeWithTag(tag).performScrollTo().performClick()

    @Test fun `patient answers every question and saves`() {
        launch()
        compose.onNodeWithText(text(R.string.checkin_q_pain)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.checkin_progress, 1, 7)).assertIsDisplayed()
        tap("pain-2")

        compose.onNodeWithText(text(R.string.checkin_q_breathlessness)).assertIsDisplayed()
        tap("level-MILD")
        compose.onNodeWithText(text(R.string.checkin_q_fatigue)).assertIsDisplayed()
        tap("level-NONE")
        compose.onNodeWithText(text(R.string.checkin_q_chest_pain)).assertIsDisplayed()
        tap("chest-no")

        compose.onNodeWithText(text(R.string.checkin_q_heart_rate)).assertIsDisplayed()
        compose.onNodeWithTag("heart-rate").performTextInput("300")
        tap("next")
        compose.onNodeWithTag("vitals-error").assertIsDisplayed()
        compose.onNodeWithTag("heart-rate").performTextReplacement("76")
        tap("next")

        compose.onNodeWithText(text(R.string.checkin_q_blood_pressure)).assertIsDisplayed()
        tap("skip")

        compose.onNodeWithText(text(R.string.checkin_review_title)).assertIsDisplayed()
        compose.onNodeWithText("76").assertIsDisplayed()
        tap("submit")

        compose.waitForIdle()
        assertTrue(savedCalled)
        assertFalse(emergencyCalled)
        assertEquals(CheckInAnswers(2, SymptomLevel.MILD, SymptomLevel.NONE, false, 76, null, null, null), saved.captured)
    }

    @Test fun `severe breathlessness goes straight to the emergency screen`() {
        launch()
        tap("pain-6")
        tap("level-SEVERE")

        compose.waitForIdle()
        assertTrue(emergencyCalled)
        assertEquals(SymptomLevel.SEVERE, saved.captured.breathlessness)
        assertEquals(EmergencyRule.NOT_ASKED_NOTE, saved.captured.notes)
    }

    @Test fun `chest pain goes straight to the emergency screen`() {
        launch()
        tap("pain-0")
        tap("level-NONE")
        tap("level-NONE")
        tap("chest-yes")

        compose.waitForIdle()
        assertTrue(emergencyCalled)
        assertTrue(saved.captured.chestPain)
    }

    @Test fun `back returns to the previous question`() {
        launch()
        tap("pain-4")
        compose.onNodeWithText(text(R.string.common_back)).performClick()
        compose.onNodeWithText(text(R.string.checkin_q_pain)).assertIsDisplayed()
    }
}
