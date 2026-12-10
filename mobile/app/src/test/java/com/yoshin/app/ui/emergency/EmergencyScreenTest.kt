package com.yoshin.app.ui.emergency

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yoshin.app.R
import com.yoshin.app.ui.theme.YoshinTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class EmergencyScreenTest {
    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test fun `one tap calls the emergency number, and the personal contact is offered`() {
        val called = mutableListOf<String>()
        compose.setContent {
            YoshinTheme {
                EmergencyScreen(EmergencyUiState("999", "+8801700000009"), fromCheckIn = true, onCall = { called += it }, onDone = {})
            }
        }
        compose.onNodeWithText(context.getString(R.string.emergency_from_checkin)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.emergency_call_number, "999")).assertIsDisplayed()

        compose.onNodeWithTag("call-emergency").performClick()
        compose.onNodeWithTag("call-contact").performClick()

        assertEquals(listOf("999", "+8801700000009"), called)
    }

    @Test fun `without a personal contact only the emergency number is shown`() {
        compose.setContent {
            YoshinTheme { EmergencyScreen(EmergencyUiState("999", null), fromCheckIn = false, onCall = {}, onDone = {}) }
        }
        compose.onNodeWithTag("call-contact").assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.emergency_from_checkin)).assertDoesNotExist()
    }

    @Test fun `dial opens the phone's dialer with the number, no permission needed`() {
        dial(context, "999")
        val intent = shadowOf(context).nextStartedActivity
        assertEquals(Intent.ACTION_DIAL, intent.action)
        assertEquals("tel:999", intent.dataString)
    }
}
