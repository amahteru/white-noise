package io.github.amahteru.whitenoise.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.tooling.preview.Preview
import io.github.amahteru.whitenoise.R
import io.github.amahteru.whitenoise.domain.DailyStopSchedule
import io.github.amahteru.whitenoise.domain.ThemeMode
import io.github.amahteru.whitenoise.ui.components.SectionHeader
import io.github.amahteru.whitenoise.ui.components.SliderSettingRow
import io.github.amahteru.whitenoise.ui.components.SwitchSettingRow
import io.github.amahteru.whitenoise.ui.components.TimeSettingRow
import io.github.amahteru.whitenoise.ui.theme.WhiteNoiseTheme
import io.github.amahteru.whitenoise.ui.theme.spacing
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
                    top = innerPadding.calculateTopPadding() + MaterialTheme.spacing.medium,
                    bottom =
                        innerPadding.calculateBottomPadding() + MaterialTheme.spacing.extraLarge,
                )
    ) {
        SectionHeader("音频控制")
        SliderSettingRow(
            icon = R.drawable.ic_volume_up,
            title = "音量大小",
            value = volume,
            onValueChange = onVolumePreview,
            onValueCommitted = onVolumeChanged,
            valueRange = 0f..1f,
        )
        SliderSettingRow(
            icon = R.drawable.ic_tune,
            title = "左右耳平衡",
            value = balance,
            onValueChange = onBalancePreview,
            onValueCommitted = onBalanceChanged,
            valueRange = -1f..1f,
            labels = listOf("偏左", "居中", "偏右"),
            steps = 9,
        )

        SectionDivider()
        SectionHeader("定时关闭")
        var sleepTimerPreview by remember(sleepTimer) { mutableIntStateOf(sleepTimer) }
        SliderSettingRow(
            icon = R.drawable.ic_schedule,
            title = "倒计时长: $sleepTimerPreview 分钟",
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
            title = "指定时间关闭",
            summary = "将在 ${stopTime.format()} 自动关闭",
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
        SectionHeader("每日定时关闭")
        SwitchSettingRow(
            icon = R.drawable.ic_alarm,
            title = "启用每日定时关闭",
            summary = dailyStopSummary(dailyStop),
            checked = dailyStop.enabled,
            onCheckedChange = { onDailyStopChanged(dailyStop.copy(enabled = it)) },
        )
        val dailyStopTime = LocalTime.of(dailyStop.hour, dailyStop.minute)
        TimeSettingRow(
            icon = R.drawable.ic_schedule,
            title = "关闭时间",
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
                        start = MaterialTheme.spacing.medium,
                        end = MaterialTheme.spacing.medium,
                        top = MaterialTheme.spacing.small,
                    )
        ) {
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
                    Text(day.label)
                }
            }
        }

        SectionDivider()
        SectionHeader("高级功能")
        SwitchSettingRow(
            icon = R.drawable.ic_surround_sound,
            title = "3D 空间音频 (双耳渲染)",
            checked = isSpatialAudioEnabled,
            onCheckedChange = onSpatialAudioEnabledChanged,
        )

        SectionDivider()
        SectionHeader("外观与显示")
        SingleChoiceSegmentedButtonRow(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(
                        start = MaterialTheme.spacing.medium,
                        end = MaterialTheme.spacing.medium,
                        top = MaterialTheme.spacing.small,
                    )
        ) {
            ThemeMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = themeMode == mode,
                    onClick = { onThemeModeChanged(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                ) {
                    Text(mode.label)
                }
            }
        }
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(modifier = Modifier.padding(vertical = MaterialTheme.spacing.medium))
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
    Column(modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        ) {
            Button(
                onClick = onStart,
                enabled = !isTimerRunning && canStart,
                modifier = Modifier.weight(1f),
            ) {
                Text(if (isPaused) "继续" else "开始")
            }
            OutlinedButton(
                onClick = if (isPaused) onCancel else onPause,
                enabled = isTimerRunning || isPaused,
                modifier = Modifier.weight(1f),
            ) {
                Text(if (isPaused) "取消" else "暂停")
            }
        }

        if (isTimerRunning || isPaused) {
            val total = totalTimeMillis.takeIf { it > 0L } ?: remainingTimeMillis
            val progress = (remainingTimeMillis.toFloat() / total).coerceIn(0f, 1f)
            val remaining = Duration.ofMillis(remainingTimeMillis)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "剩余时间: %02d:%02d".format(remaining.toMinutes(), remaining.toSecondsPart()),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.small),
                strokeCap = StrokeCap.Round,
            )
        }
    }
}

private val ThemeMode.label: String
    get() =
        when (this) {
            ThemeMode.SYSTEM -> "跟随系统"
            ThemeMode.LIGHT -> "浅色"
            ThemeMode.DARK -> "深色"
        }

private val DayOfWeek.label: String
    get() = "一二三四五六日"[ordinal].toString()

private fun LocalTime.format(): String = "%02d:%02d".format(hour, minute)

private fun minutesUntil(time: LocalTime): Int {
    val now = LocalDateTime.now()
    val today = now.toLocalDate().atTime(time)
    val target = if (today.isBefore(now)) today.plusDays(1) else today
    return Duration.between(now, target).toMinutes().toInt().coerceAtLeast(1)
}

private fun dailyStopSummary(schedule: DailyStopSchedule): String {
    if (!schedule.enabled) return "到点自动停止播放，无需每天设置"
    val nextStopAt = schedule.nextStopAt(System.currentTimeMillis()) ?: return "请至少选择一天"
    val nextDate = Instant.ofEpochMilli(nextStopAt).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    val dayText =
        when (nextDate) {
            today -> "今天"
            today.plusDays(1) -> "明天"
            else -> "周" + nextDate.dayOfWeek.label
        }
    return "下次：$dayText %02d:%02d 停止播放".format(schedule.hour, schedule.minute)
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
