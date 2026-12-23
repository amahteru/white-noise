package io.github.amahteru.whitenoise.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.amahteru.whitenoise.R
import java.time.LocalTime

@Composable
fun TimeSettingRow(
    @DrawableRes icon: Int,
    title: String,
    summary: String,
    time: LocalTime,
    onTimeSelected: (LocalTime) -> Unit,
) {
    var showPicker by remember { mutableStateOf(false) }
    ListItem(
        supportingContent = { Text(summary) },
        leadingContent = { Icon(painterResource(icon), contentDescription = null) },
        trailingContent = {
            OutlinedButton(onClick = { showPicker = true }) {
                Text(stringResource(R.string.action_set_time))
            }
        },
    ) {
        Text(title)
    }
    if (showPicker) {
        ClockTimePickerDialog(
            initial = time,
            onDismiss = { showPicker = false },
            onConfirm = {
                onTimeSelected(it)
                showPicker = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClockTimePickerDialog(
    initial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val state =
        rememberTimePickerState(
            initialHour = initial.hour,
            initialMinute = initial.minute,
            is24Hour = true,
        )
    var displayMode by remember { mutableStateOf(TimePickerDisplayMode.Picker) }
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { TimePickerDialogDefaults.Title(displayMode = displayMode) },
        modeToggleButton = {
            TimePickerDialogDefaults.DisplayModeToggle(
                onDisplayModeChange = {
                    displayMode =
                        if (displayMode == TimePickerDisplayMode.Picker) TimePickerDisplayMode.Input
                        else TimePickerDisplayMode.Picker
                },
                displayMode = displayMode,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) },
                enabled = state.isInputValid,
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    ) {
        if (displayMode == TimePickerDisplayMode.Picker) {
            TimePicker(state = state)
        } else {
            TimeInput(state = state)
        }
    }
}
