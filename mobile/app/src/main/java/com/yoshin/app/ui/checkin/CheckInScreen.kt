package com.yoshin.app.ui.checkin

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.SentimentDissatisfied
import androidx.compose.material.icons.filled.SentimentNeutral
import androidx.compose.material.icons.filled.SentimentSatisfied
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yoshin.app.R
import com.yoshin.app.domain.SymptomLevel
import com.yoshin.app.ui.components.AnswerButton
import com.yoshin.app.ui.components.BigButton
import com.yoshin.app.ui.components.BigOutlinedButton
import com.yoshin.app.ui.components.BigTouch
import com.yoshin.app.ui.theme.EmergencyRed
import com.yoshin.app.ui.theme.SuccessGreen
import com.yoshin.app.ui.theme.WarningAmber

@Composable
fun CheckInRoute(
    onClose: () -> Unit,
    onSaved: () -> Unit,
    onEmergency: () -> Unit,
    viewModel: CheckInViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.outcome) {
        when (state.outcome) {
            CheckInOutcome.SAVED -> onSaved()
            CheckInOutcome.EMERGENCY -> onEmergency()
            null -> Unit
        }
    }
    CheckInScreen(
        state = state,
        actions = CheckInActions(
            onPain = viewModel::answerPain,
            onBreathlessness = viewModel::answerBreathlessness,
            onFatigue = viewModel::answerFatigue,
            onChestPain = viewModel::answerChestPain,
            onHeartRateChange = viewModel::onHeartRateChange,
            onSystolicChange = viewModel::onSystolicChange,
            onDiastolicChange = viewModel::onDiastolicChange,
            onConfirmHeartRate = viewModel::confirmHeartRate,
            onSkipHeartRate = viewModel::skipHeartRate,
            onConfirmBloodPressure = viewModel::confirmBloodPressure,
            onSkipBloodPressure = viewModel::skipBloodPressure,
            onSubmit = viewModel::submit,
            onRetry = viewModel::retrySave,
            onBack = { if (!viewModel.back()) onClose() },
            onClose = onClose,
        ),
    )
}

/** Everything the screen can ask the view model to do (keeps the screen testable without Hilt). */
data class CheckInActions(
    val onPain: (Int) -> Unit = {},
    val onBreathlessness: (SymptomLevel) -> Unit = {},
    val onFatigue: (SymptomLevel) -> Unit = {},
    val onChestPain: (Boolean) -> Unit = {},
    val onHeartRateChange: (String) -> Unit = {},
    val onSystolicChange: (String) -> Unit = {},
    val onDiastolicChange: (String) -> Unit = {},
    val onConfirmHeartRate: () -> Unit = {},
    val onSkipHeartRate: () -> Unit = {},
    val onConfirmBloodPressure: () -> Unit = {},
    val onSkipBloodPressure: () -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onClose: () -> Unit = {},
)

@Composable
fun CheckInScreen(state: CheckInUiState, actions: CheckInActions) {
    BackHandler(onBack = actions.onBack)
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = actions.onBack, modifier = Modifier.defaultMinSize(minHeight = BigTouch)) {
                Text(stringResource(R.string.common_back), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.checkin_progress, state.stepNumber, state.stepCount),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = actions.onClose, modifier = Modifier.defaultMinSize(minHeight = BigTouch)) {
                Text(stringResource(R.string.common_close), style = MaterialTheme.typography.labelLarge)
            }
        }
        LinearProgressIndicator(
            progress = { state.stepNumber / state.stepCount.toFloat() },
            modifier = Modifier.fillMaxWidth(),
        )

        when (state.step) {
            CheckInStep.PAIN -> PainQuestion(state.pain, actions.onPain)
            CheckInStep.BREATHLESSNESS -> LevelQuestion(R.string.checkin_q_breathlessness, state.breathlessness, actions.onBreathlessness)
            CheckInStep.FATIGUE -> LevelQuestion(R.string.checkin_q_fatigue, state.fatigue, actions.onFatigue)
            CheckInStep.CHEST_PAIN -> ChestPainQuestion(state.chestPain, actions.onChestPain)
            CheckInStep.HEART_RATE -> HeartRateQuestion(state, actions)
            CheckInStep.BLOOD_PRESSURE -> BloodPressureQuestion(state, actions)
            CheckInStep.REVIEW -> Review(state, actions)
        }

        if (state.saveFailed) {
            Text(
                stringResource(R.string.checkin_save_failed),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
            BigOutlinedButton(text = stringResource(R.string.common_retry), onClick = actions.onRetry)
        }
    }
}

@Composable
private fun Question(@StringRes text: Int, hint: Int? = null) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.semantics { heading() }.testTag("question"),
    )
    hint?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyLarge) }
}

@Composable
private fun PainQuestion(selected: Int?, onAnswer: (Int) -> Unit) {
    Question(R.string.checkin_q_pain, R.string.checkin_q_pain_hint)
    // 0–10 in rows of four: each button stays well above the 56dp minimum on small phones.
    (0..10).chunked(4).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            row.forEach { value ->
                AnswerButton(
                    text = value.toString(),
                    onClick = { onAnswer(value) },
                    selected = selected == value,
                    color = painColor(value),
                    modifier = Modifier.weight(1f).testTag("pain-$value"),
                )
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private fun painColor(value: Int) = when {
    value <= 3 -> SuccessGreen
    value <= 6 -> WarningAmber
    else -> EmergencyRed
}

@Composable
private fun LevelQuestion(@StringRes question: Int, selected: SymptomLevel?, onAnswer: (SymptomLevel) -> Unit) {
    Question(question)
    AnswerButton(stringResource(R.string.level_none), { onAnswer(SymptomLevel.NONE) }, icon = Icons.Filled.SentimentSatisfied,
        selected = selected == SymptomLevel.NONE, color = SuccessGreen, modifier = Modifier.testTag("level-NONE"))
    AnswerButton(stringResource(R.string.level_mild), { onAnswer(SymptomLevel.MILD) }, icon = Icons.Filled.SentimentNeutral,
        selected = selected == SymptomLevel.MILD, color = WarningAmber, modifier = Modifier.testTag("level-MILD"))
    AnswerButton(stringResource(R.string.level_severe), { onAnswer(SymptomLevel.SEVERE) }, icon = Icons.Filled.SentimentDissatisfied,
        selected = selected == SymptomLevel.SEVERE, color = EmergencyRed, modifier = Modifier.testTag("level-SEVERE"))
}

@Composable
private fun ChestPainQuestion(selected: Boolean?, onAnswer: (Boolean) -> Unit) {
    Question(R.string.checkin_q_chest_pain)
    AnswerButton(stringResource(R.string.answer_no), { onAnswer(false) }, icon = Icons.Filled.Check,
        selected = selected == false, color = SuccessGreen, modifier = Modifier.testTag("chest-no"))
    AnswerButton(stringResource(R.string.answer_yes), { onAnswer(true) }, icon = Icons.Filled.Warning,
        selected = selected == true, color = EmergencyRed, modifier = Modifier.testTag("chest-yes"))
}

@Composable
private fun HeartRateQuestion(state: CheckInUiState, actions: CheckInActions) {
    Question(R.string.checkin_q_heart_rate, R.string.checkin_optional_hint)
    NumberField(state.heartRate, actions.onHeartRateChange, R.string.checkin_heart_rate_label, "heart-rate", ImeAction.Done)
    VitalsErrorText(state.vitalsError)
    BigButton(stringResource(R.string.common_next), actions.onConfirmHeartRate, icon = Icons.AutoMirrored.Filled.ArrowForward,
        modifier = Modifier.testTag("next"))
    BigOutlinedButton(stringResource(R.string.common_skip), actions.onSkipHeartRate, icon = Icons.Filled.SkipNext,
        modifier = Modifier.testTag("skip"))
}

@Composable
private fun BloodPressureQuestion(state: CheckInUiState, actions: CheckInActions) {
    Question(R.string.checkin_q_blood_pressure, R.string.checkin_optional_hint)
    NumberField(state.systolic, actions.onSystolicChange, R.string.checkin_systolic_label, "systolic", ImeAction.Next)
    NumberField(state.diastolic, actions.onDiastolicChange, R.string.checkin_diastolic_label, "diastolic", ImeAction.Done)
    VitalsErrorText(state.vitalsError)
    BigButton(stringResource(R.string.common_next), actions.onConfirmBloodPressure, icon = Icons.AutoMirrored.Filled.ArrowForward,
        modifier = Modifier.testTag("next"))
    BigOutlinedButton(stringResource(R.string.common_skip), actions.onSkipBloodPressure, icon = Icons.Filled.SkipNext,
        modifier = Modifier.testTag("skip"))
}

@Composable
private fun NumberField(value: String, onChange: (String) -> Unit, @StringRes label: Int, tag: String, ime: ImeAction) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineMedium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ime),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

@Composable
private fun VitalsErrorText(error: VitalsError?) {
    error ?: return
    val text = when (error) {
        VitalsError.HEART_RATE_RANGE -> stringResource(R.string.checkin_error_heart_rate, 20, 250)
        VitalsError.SYSTOLIC_RANGE -> stringResource(R.string.checkin_error_systolic, 50, 300)
        VitalsError.DIASTOLIC_RANGE -> stringResource(R.string.checkin_error_diastolic, 20, 200)
        VitalsError.BP_INCOMPLETE -> stringResource(R.string.checkin_error_bp_incomplete)
        VitalsError.BP_ORDER -> stringResource(R.string.checkin_error_bp_order)
    }
    Text(
        text,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("vitals-error"),
    )
}

@Composable
private fun Review(state: CheckInUiState, actions: CheckInActions) {
    Question(R.string.checkin_review_title)
    ReviewLine(R.string.checkin_review_pain, state.pain?.toString().orEmpty())
    ReviewLine(R.string.checkin_review_breathlessness, levelText(state.breathlessness))
    ReviewLine(R.string.checkin_review_fatigue, levelText(state.fatigue))
    ReviewLine(R.string.checkin_review_chest_pain, stringResource(if (state.chestPain == true) R.string.answer_yes else R.string.answer_no))
    ReviewLine(R.string.checkin_review_heart_rate, state.heartRate.ifEmpty { stringResource(R.string.checkin_review_skipped) })
    ReviewLine(
        R.string.checkin_review_blood_pressure,
        if (state.systolic.isEmpty()) stringResource(R.string.checkin_review_skipped) else "${state.systolic}/${state.diastolic}",
    )
    BigButton(
        text = stringResource(if (state.saving) R.string.checkin_saving else R.string.checkin_submit),
        onClick = actions.onSubmit,
        enabled = !state.saving,
        icon = Icons.Filled.Check,
        modifier = Modifier.testTag("submit"),
    )
    BigOutlinedButton(stringResource(R.string.common_back), actions.onBack, icon = Icons.AutoMirrored.Filled.ArrowBack)
    Text(stringResource(R.string.checkin_offline_note), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun ReviewLine(@StringRes label: Int, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun levelText(level: SymptomLevel?): String = when (level) {
    SymptomLevel.NONE -> stringResource(R.string.level_none)
    SymptomLevel.MILD -> stringResource(R.string.level_mild)
    SymptomLevel.SEVERE -> stringResource(R.string.level_severe)
    null -> ""
}

