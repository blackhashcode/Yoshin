package com.yoshin.app.ui.emergency

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yoshin.app.R
import com.yoshin.app.ui.components.BigButton
import com.yoshin.app.ui.components.BigOutlinedButton
import com.yoshin.app.ui.components.Page
import com.yoshin.app.ui.theme.EmergencyRed

@Composable
fun EmergencyRoute(onDone: () -> Unit, fromCheckIn: Boolean, viewModel: EmergencyViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    EmergencyScreen(state = state, fromCheckIn = fromCheckIn, onCall = { dial(context, it) }, onDone = onDone)
}

@Composable
fun EmergencyScreen(state: EmergencyUiState, fromCheckIn: Boolean, onCall: (String) -> Unit, onDone: () -> Unit) {
    Page(title = stringResource(R.string.emergency_title)) {
        if (fromCheckIn) {
            Text(stringResource(R.string.emergency_from_checkin), style = MaterialTheme.typography.titleLarge, color = EmergencyRed)
        }
        Text(stringResource(R.string.emergency_body), style = MaterialTheme.typography.bodyLarge)
        BigButton(
            text = stringResource(R.string.emergency_call_number, state.emergencyNumber),
            onClick = { onCall(state.emergencyNumber) },
            icon = Icons.Filled.Call,
            color = EmergencyRed,
            modifier = Modifier.height(96.dp).fillMaxWidth().testTag("call-emergency"),
        )
        state.personalNumber?.let { number ->
            BigOutlinedButton(
                text = stringResource(R.string.emergency_call_contact, number),
                onClick = { onCall(number) },
                icon = Icons.Filled.Person,
                modifier = Modifier.testTag("call-contact"),
            )
        }
        Text(stringResource(R.string.emergency_works_offline), style = MaterialTheme.typography.bodyMedium)
        BigOutlinedButton(text = stringResource(R.string.emergency_done), onClick = onDone, icon = Icons.Filled.Home)
    }
}

/**
 * Opens the phone's dialer with the number filled in. Android does not let apps place calls to
 * emergency numbers themselves, so the dialer is the reliable path; it needs no permission and
 * no internet (a mobile signal is enough).
 */
fun dial(context: Context, number: String) {
    val intent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        // Tablet without telephony: nothing to open. The number stays visible on the button.
    }
}
