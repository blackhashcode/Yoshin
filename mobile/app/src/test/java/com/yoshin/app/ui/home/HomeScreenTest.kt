package com.yoshin.app.ui.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yoshin.app.R
import com.yoshin.app.domain.SyncOverview
import com.yoshin.app.ui.theme.YoshinTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun show(state: HomeUiState, onSyncNow: () -> Unit = {}) = compose.setContent {
        YoshinTheme { HomeScreen(state, onStartCheckIn = {}, onEmergency = {}, onSyncNow = onSyncNow, onSignOut = {}) }
    }

    private fun sync(pending: Int = 0, offline: Boolean = false, last: Instant? = null) =
        SyncOverview(pending, 0, running = false, waitingForNetwork = offline, lastSyncedAt = last, lastError = null)

    @Test fun `shows that today's check-in is still to do`() {
        show(HomeUiState(loading = false, name = "Sample Patient", sync = sync()))
        compose.onNodeWithText(context.getString(R.string.home_greeting, "Sample Patient")).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.home_today_todo)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.home_start_checkin)).assertIsDisplayed()
    }

    @Test fun `unsent answers while offline are visible`() {
        show(HomeUiState(loading = false, checkedInTodayAt = Instant.now(), sync = sync(pending = 2, offline = true)))
        compose.onNodeWithText(context.getString(R.string.home_today_done)).assertIsDisplayed()
        compose.onNodeWithText(context.resources.getQuantityString(R.plurals.sync_waiting_offline, 2, 2)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.sync_never)).assertIsDisplayed()
    }

    @Test fun `everything sent shows the all-clear and send now triggers a sync`() {
        var synced = false
        show(HomeUiState(loading = false, sync = sync(last = Instant.now())), onSyncNow = { synced = true })
        compose.onNodeWithText(context.getString(R.string.sync_all_sent)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.sync_now)).performScrollTo().performClick()
        assertTrue(synced)
    }
}
