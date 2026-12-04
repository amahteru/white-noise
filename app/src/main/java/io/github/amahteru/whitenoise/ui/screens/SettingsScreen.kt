package io.github.amahteru.whitenoise.ui.screens

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.github.amahteru.whitenoise.R
import io.github.amahteru.whitenoise.domain.DailyStopSchedule
import io.github.amahteru.whitenoise.domain.ThemeMode
import io.github.amahteru.whitenoise.ui.components.SectionHeader
import io.github.amahteru.whitenoise.ui.components.SliderSettingRow
import io.github.amahteru.whitenoise.ui.components.SwitchSettingRow
import io.github.amahteru.whitenoise.ui.components.TimeSettingRow
import io.github.amahteru.whitenoise.ui.theme.AppSpacing
import io.github.amahteru.whitenoise.ui.theme.WhiteNoiseTheme
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

private const val MAX_SLEEP_TIMER_MINUTES = 120
private const val SLEEP_TIMER_STEP_MINUTES = 10

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    innerPadding: PaddingValues,
    volume: Float,
    onVolumePreview: (Float) -> Unit,
    onVolumeChanged: (Float) -> Unit,
    balance: Float,
    onBalancePreview: (Float) -> Unit,
    onBalanceChanged: (Float) -> Unit,
    sleepTimer: Int,
    onSleepTimerChanged: (Int) -> Unit,
    isTimerRunning: Boolean,
    onStartTimer: () -> Unit,
    onPauseTimer: () -> Unit,
    onCancelTimer: () -> Unit,
    remainingTimeMillis: Long,
    totalTimeMillis: Long,
    themeMode: ThemeMode,
    onThemeModeChanged: (ThemeMode) -> Unit,
    isSpatialAudioEnabled: Boolean,
    onSpatialAudioEnabledChanged: (Boolean) -> Unit,
    dailyStop: DailyStopSchedule,
    onDailyStopChanged: (DailyStopSchedule) -> Unit,
) {
    Column(
        modifier =
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    top = innerPadding.calculateTopPadding() + AppSpacing.lg,
                    bottom = innerPadding.calculateBottomPadding() + AppSpacing.xxl,
                )
    ) {
        SectionHeader(stringResource(R.string.settings_section_audio))
        SliderSettingRow(
            icon = R.drawable.ic_volume_up,
            title = stringResource(R.string.settings_volume),
            value = volume,
            onValueChange = onVolumePreview,
            onValueCommitted = onVolumeChanged,
            valueRange = 0f..1f,
        )
        SliderSettingRow(
            icon = R.drawable.ic_tune,
            title = stringResource(R.string.settings_balance),
            value = balance,
            onValueChange = onBalancePreview,
            onValueCommitted = onBalanceChanged,
            valueRange = -1f..1f,
            labels =
                listOf(
                    stringResource(R.string.settings_balance_left),
                    stringResource(R.string.settings_balance_center),
                    stringResource(R.string.settings_balance_right),
                ),
            steps = 9,
        )

        SectionDivider()
        SectionHeader(stringResource(R.string.settings_section_sleep_timer))
        var sleepTimerPreview by remember(sleepTimer) { mutableIntStateOf(sleepTimer) }
        SliderSettingRow(
            icon = R.drawable.ic_schedule,
            title = stringResource(R.string.sleep_timer_duration, sleepTimerPreview),
            value = sleepTimer.coerceAtMost(MAX_SLEEP_TIMER_MINUTES).toFloat(),
            onValueChange = { sleepTimerPreview = it.roundToInt() },
            onValueCommitted = { onSleepTimerChanged(it.roundToInt()) },
            valueRange = 0f..MAX_SLEEP_TIMER_MINUTES.toFloat(),
            labels = listOf(0, MAX_SLEEP_TIMER_MINUTES / 2, MAX_SLEEP_TIMER_MINUTES).map { "$it" },
            steps = MAX_SLEEP_TIMER_MINUTES / SLEEP_TIMER_STEP_MINUTES - 1,
        )
        val hasTimer = isTimerRunning || remainingTimeMillis > 0L
        val stopTime =
            LocalTime.now()
                .plus(
                    if (hasTimer) Duration.ofMillis(remainingTimeMillis)
                    else Duration.ofMinutes(sleepTimerPreview.toLong())
                )
        TimeSettingRow(
            icon = R.drawable.ic_schedule,
            title = stringResource(R.string.sleep_timer_stop_at),
            summary = stringResource(R.string.sleep_timer_stop_at_summary, stopTime.format()),
            time = stopTime,
            onTimeSelected = { onSleepTimerChanged(minutesUntil(it)) },
        )
        SleepTimerControls(
            isTimerRunning = isTimerRunning,
            canStart = sleepTimer > 0 || remainingTimeMillis > 0L,
            remainingTimeMillis = remainingTimeMillis,
            totalTimeMillis = totalTimeMillis,
            onStart = onStartTimer,
            onPause = onPauseTimer,
            onCancel = onCancelTimer,
        )

        SectionDivider()
        SectionHeader(stringResource(R.string.settings_section_daily_stop))
        SwitchSettingRow(
            icon = R.drawable.ic_alarm,
            title = stringResource(R.string.daily_stop_enable),
            summary = dailyStopSummary(dailyStop),
            checked = dailyStop.enabled,
            onCheckedChange = { onDailyStopChanged(dailyStop.copy(enabled = it)) },
        )
        val dailyStopTime = LocalTime.of(dailyStop.hour, dailyStop.minute)
        TimeSettingRow(
            icon = R.drawable.ic_schedule,
            title = stringResource(R.string.daily_stop_time),
            summary = dailyStopTime.format(),
            time = dailyStopTime,
            onTimeSelected = {
                onDailyStopChanged(dailyStop.copy(minuteOfDay = it.hour * 60 + it.minute))
            },
        )
        MultiChoiceSegmentedButtonRow(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(
                        start = AppSpacing.lg,
                        end = AppSpacing.lg,
                        top = AppSpacing.sm,
                    )
        ) {
            val weekdays = stringArrayResource(R.array.weekdays_short)
            DayOfWeek.entries.forEachIndexed { index, day ->
                SegmentedButton(
                    checked = day in dailyStop.days,
                    onCheckedChange = { checked ->
                        val days = if (checked) dailyStop.days + day else dailyStop.days - day
                        onDailyStopChanged(dailyStop.copy(days = days))
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, DayOfWeek.entries.size),
                    icon = {},
                ) {
                    Text(weekdays[day.ordinal])
                }
            }
        }

        SectionDivider()
        SectionHeader(stringResource(R.string.settings_section_advanced))
        SwitchSettingRow(
            icon = R.drawable.ic_surround_sound,
            title = stringResource(R.string.settings_spatial_audio),
            checked = isSpatialAudioEnabled,
            onCheckedChange = onSpatialAudioEnabledChanged,
        )

        SectionDivider()
        SectionHeader(stringResource(R.string.settings_section_appearance))
        SingleChoiceSegmentedButtonRow(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(
                        start = AppSpacing.lg,
                        end = AppSpacing.lg,
                        top = AppSpacing.sm,
                    )
        ) {
            ThemeMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = themeMode == mode,
                    onClick = { onThemeModeChanged(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                ) {
                    Text(stringResource(mode.label))
                }
            }
        }
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(modifier = Modifier.padding(vertical = AppSpacing.lg))
}

@Composable
private fun SleepTimerControls(
    isTimerRunning: Boolean,
    canStart: Boolean,
    remainingTimeMillis: Long,
    totalTimeMillis: Long,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onCancel: () -> Unit,
) {
    val isPaused = !isTimerRunning && remainingTimeMillis > 0L
    Column(modifier = Modifier.padding(horizontal = AppSpacing.lg)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = AppSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.lg),
        ) {
            Button(
                onClick = onStart,
                enabled = !isTimerRunning && canStart,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    stringResource(if (isPaused) R.string.action_resume else R.string.action_start)
                )
            }
            OutlinedButton(
                onClick = if (isPaused) onCancel else onPause,
                enabled = isTimerRunning || isPaused,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    stringResource(if (isPaused) R.string.action_cancel else R.string.action_pause)
                )
            }
        }

        if (isTimerRunning || isPaused) {
            val total = totalTimeMillis.takeIf { it > 0L } ?: remainingTimeMillis
            val progress = (remainingTimeMillis.toFloat() / total).coerceIn(0f, 1f)
            val remaining = Duration.ofMillis(remainingTimeMillis)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = AppSpacing.lg),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(
                        R.string.sleep_timer_remaining,
                        remaining.toMinutes(),
                        remaining.toSecondsPart(),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().padding(top = AppSpacing.sm),
                strokeCap = StrokeCap.Round,
            )
        }
    }
}

@get:StringRes
private val ThemeMode.label: Int
    get() =
        when (this) {
            ThemeMode.SYSTEM -> R.string.theme_system
            ThemeMode.LIGHT -> R.string.theme_light
            ThemeMode.DARK -> R.string.theme_dark
        }

private fun LocalTime.format(): String = "%02d:%02d".format(hour, minute)

private fun minutesUntil(time: LocalTime): Int {
    val now = LocalDateTime.now()
    val today = now.toLocalDate().atTime(time)
    val target = if (today.isBefore(now)) today.plusDays(1) else today
    return Duration.between(now, target).toMinutes().toInt().coerceAtLeast(1)
}

@Composable
private fun dailyStopSummary(schedule: DailyStopSchedule): String {
    if (!schedule.enabled) return stringResource(R.string.daily_stop_summary_disabled)
    val nextStopAt =
        schedule.nextStopAt(System.currentTimeMillis())
            ?: return stringResource(R.string.daily_stop_summary_no_days)
    val nextDate = Instant.ofEpochMilli(nextStopAt).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    val dayText =
        when (nextDate) {
            today -> stringResource(R.string.daily_stop_today)
            today.plusDays(1) -> stringResource(R.string.daily_stop_tomorrow)
            else ->
                stringResource(
                    R.string.daily_stop_weekday,
                    stringArrayResource(R.array.weekdays_short)[nextDate.dayOfWeek.ordinal],
                )
        }
    val time = LocalTime.of(schedule.hour, schedule.minute).format()
    return stringResource(R.string.daily_stop_summary_next, dayText, time)
}

@Preview(name = "Light", showBackground = true, heightDp = 1400)
@Preview(
    name = "Dark",
    showBackground = true,
    heightDp = 1400,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun SettingsScreenPreview() {
    WhiteNoiseTheme {
        Surface {
            SettingsScreen(
                innerPadding = PaddingValues(),
                volume = 0.6f,
                onVolumePreview = {},
                onVolumeChanged = {},
                balance = -0.2f,
                onBalancePreview = {},
                onBalanceChanged = {},
                sleepTimer = 30,
                onSleepTimerChanged = {},
                isTimerRunning = true,
                onStartTimer = {},
                onPauseTimer = {},
                onCancelTimer = {},
                remainingTimeMillis = 12 * 60000L + 34000L,
                totalTimeMillis = 30 * 60000L,
                themeMode = ThemeMode.SYSTEM,
                onThemeModeChanged = {},
                isSpatialAudioEnabled = true,
                onSpatialAudioEnabledChanged = {},
                dailyStop = DailyStopSchedule(enabled = true),
                onDailyStopChanged = {},
            )
        }
    }
}
