package com.yoshin.app.ui.home

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yoshin.app.R
import com.yoshin.app.domain.SyncOverview
import com.yoshin.app.ui.components.BigButton
import com.yoshin.app.ui.components.BigOutlinedButton
import com.yoshin.app.ui.components.Page
import com.yoshin.app.ui.theme.EmergencyRed
import com.yoshin.app.ui.theme.SuccessGreen
import com.yoshin.app.ui.theme.WarningAmber
import java.time.Instant

@Composable
fun HomeRoute(onStartCheckIn: () -> Unit, onEmergency: () -> Unit, viewModel: HomeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        onStartCheckIn = onStartCheckIn,
        onEmergency = onEmergency,
        onSyncNow = viewModel::syncNow,
        onSignOut = viewModel::signOut,
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onStartCheckIn: () -> Unit,
    onEmergency: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
) {
    var confirmSignOut by remember { mutableStateOf(false) }
    val title = state.name?.let { stringResource(R.string.home_greeting, it) } ?: stringResource(R.string.home_greeting_plain)

    Page(title = title) {
        TodayCard(state.checkedInTodayAt)
        BigButton(
            text = stringResource(if (state.checkedInTodayAt == null) R.string.home_start_checkin else R.string.home_checkin_again),
            onClick = onStartCheckIn,
            icon = Icons.Filled.FavoriteBorder,
        )
        BigButton(
            text = stringResource(R.string.emergency_open),
            onClick = onEmergency,
            icon = Icons.Filled.LocalHospital,
            color = EmergencyRed,
        )
        SyncCard(state.sync, onSyncNow)
        BigOutlinedButton(
            text = stringResource(R.string.home_sign_out),
            onClick = { confirmSignOut = true },
            icon = Icons.AutoMirrored.Filled.Logout,
        )
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(stringResource(R.string.home_sign_out)) },
            text = {
                val pending = state.sync.pendingCount
                Text(
                    if (pending > 0) pluralStringResource(R.plurals.home_sign_out_pending, pending, pending)
                    else stringResource(R.string.home_sign_out_confirm),
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text(stringResource(R.string.home_sign_out)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

@Composable
private fun TodayCard(checkedInAt: Instant?) {
    val done = checkedInAt != null
    StatusCard(
        icon = if (done) Icons.Filled.CheckCircle else Icons.Filled.FavoriteBorder,
        tint = if (done) SuccessGreen else WarningAmber,
        title = stringResource(if (done) R.string.home_today_done else R.string.home_today_todo),
        detail = checkedInAt?.let { stringResource(R.string.home_today_done_at, formatTime(it)) },
        tag = "today",
    )
}

@Composable
private fun SyncCard(sync: SyncOverview, onSyncNow: () -> Unit) {
    val (icon, tint, title) = when {
        sync.running -> Triple(Icons.Filled.Sync, MaterialTheme.colorScheme.primary, stringResource(R.string.sync_running))
        sync.pendingCount > 0 && sync.waitingForNetwork ->
            Triple(Icons.Filled.CloudOff, WarningAmber, pluralStringResource(R.plurals.sync_waiting_offline, sync.pendingCount, sync.pendingCount))
        sync.pendingCount > 0 ->
            Triple(Icons.Filled.CloudUpload, WarningAmber, pluralStringResource(R.plurals.sync_pending, sync.pendingCount, sync.pendingCount))
        sync.rejectedCount > 0 ->
            Triple(Icons.Filled.ErrorOutline, EmergencyRed, pluralStringResource(R.plurals.sync_rejected, sync.rejectedCount, sync.rejectedCount))
        else -> Triple(Icons.Filled.CloudDone, SuccessGreen, stringResource(R.string.sync_all_sent))
    }
    val detail = sync.lastSyncedAt?.let { stringResource(R.string.sync_last, formatRelative(it)) }
        ?: stringResource(R.string.sync_never)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusCard(icon = icon, tint = tint, title = title, detail = detail, tag = "sync")
        BigOutlinedButton(text = stringResource(R.string.sync_now), onClick = onSyncNow, icon = Icons.Filled.Sync, enabled = !sync.running)
    }
}

@Composable
private fun StatusCard(icon: ImageVector, tint: Color, title: String, detail: String?, tag: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(40.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge)
                detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

@Composable
private fun formatTime(instant: Instant): String =
    DateUtils.formatDateTime(LocalContext.current, instant.toEpochMilli(), DateUtils.FORMAT_SHOW_TIME)

@Composable
private fun formatRelative(instant: Instant): String =
    DateUtils.getRelativeTimeSpanString(instant.toEpochMilli(), System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
