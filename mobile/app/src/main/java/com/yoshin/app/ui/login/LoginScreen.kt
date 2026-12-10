package com.yoshin.app.ui.login

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yoshin.app.R
import com.yoshin.app.ui.components.BigButton
import com.yoshin.app.ui.components.BigOutlinedButton
import com.yoshin.app.ui.components.Page
import com.yoshin.app.ui.theme.EmergencyRed

@Composable
fun LoginRoute(onEmergency: () -> Unit, viewModel: LoginViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LoginScreen(
        state = state,
        onPhoneChange = viewModel::onPhoneChange,
        onPinChange = viewModel::onPinChange,
        onSubmit = viewModel::submit,
        onEmergency = onEmergency,
    )
}

@Composable
fun LoginScreen(
    state: LoginUiState,
    onPhoneChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onEmergency: () -> Unit,
) {
    Page(title = stringResource(R.string.login_title)) {
        Text(stringResource(R.string.login_intro), style = MaterialTheme.typography.bodyLarge)
        OutlinedTextField(
            value = state.phone,
            onValueChange = onPhoneChange,
            label = { Text(stringResource(R.string.login_phone)) },
            placeholder = { Text(stringResource(R.string.login_phone_hint)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth().testTag("phone"),
        )
        val pinState = rememberTextFieldState(state.pin)
        LaunchedEffect(pinState) {
            snapshotFlow { pinState.text.toString() }.collect(onPinChange)
        }
        OutlinedSecureTextField(
            state = pinState,
            label = { Text(stringResource(R.string.login_pin)) },
            textStyle = MaterialTheme.typography.bodyLarge,
            inputTransformation = InputTransformation.maxLengthReject(6).then { if (!asCharSequence().all(Char::isDigit)) revertAllChanges() },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            onKeyboardAction = { onSubmit() },
            modifier = Modifier.fillMaxWidth().testTag("pin"),
        )
        state.error?.let {
            Text(
                stringResource(it.message()),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        BigButton(
            text = stringResource(if (state.submitting) R.string.login_submitting else R.string.login_submit),
            onClick = onSubmit,
            enabled = !state.submitting,
            icon = Icons.AutoMirrored.Filled.Login,
        )
        Spacer(Modifier.height(24.dp))
        // Reachable without signing in: emergencies cannot wait for a login.
        BigOutlinedButton(
            text = stringResource(R.string.emergency_open),
            onClick = onEmergency,
            icon = Icons.Filled.LocalHospital,
        )
        Text(stringResource(R.string.emergency_open_hint), color = EmergencyRed, style = MaterialTheme.typography.bodyMedium)
    }
}

@StringRes
private fun LoginError.message(): Int = when (this) {
    LoginError.INVALID_PHONE -> R.string.login_error_phone
    LoginError.INVALID_PIN -> R.string.login_error_pin
    LoginError.WRONG_CREDENTIALS -> R.string.login_error_wrong
    LoginError.TOO_MANY_ATTEMPTS -> R.string.login_error_too_many
    LoginError.NOT_A_PATIENT -> R.string.login_error_not_patient
    LoginError.OFFLINE -> R.string.login_error_offline
    LoginError.SERVER -> R.string.login_error_server
}
