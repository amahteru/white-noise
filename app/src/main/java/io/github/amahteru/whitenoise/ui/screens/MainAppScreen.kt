package io.github.amahteru.whitenoise.ui.screens

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.amahteru.whitenoise.R
import io.github.amahteru.whitenoise.ui.NoiseCategory
import io.github.amahteru.whitenoise.ui.NoiseUiState
import io.github.amahteru.whitenoise.ui.NoiseViewModel

private enum class Tab(
    @DrawableRes val icon: Int,
    @StringRes val label: Int,
    @StringRes val title: Int,
    val category: NoiseCategory?,
) {
    COLORS(R.drawable.ic_palette, R.string.nav_colors, R.string.title_colors, NoiseCategory.COLOR),
    OTHERS(R.drawable.ic_forest, R.string.nav_others, R.string.title_others, NoiseCategory.OTHER),
    SETTINGS(R.drawable.ic_settings, R.string.nav_settings, R.string.nav_settings, null),
}

@Composable
fun MainAppScreen(uiState: NoiseUiState, viewModel: NoiseViewModel) {
    var selectedTab by rememberSaveable { mutableStateOf(Tab.COLORS) }
    val category = selectedTab.category
    val colorListState = rememberLazyListState()
    val otherListState = rememberLazyListState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(selectedTab.title)) })
        },
        floatingActionButton = {
            if (category != null) {
                FloatingActionButton(onClick = { viewModel.togglePlayPause() }) {
                    Icon(
                        painter =
                            painterResource(
                                if (uiState.isPlaying) R.drawable.ic_pause
                                else R.drawable.ic_play_arrow
                            ),
                        contentDescription =
                            stringResource(
                                if (uiState.isPlaying) R.string.action_pause
                                else R.string.action_play
                            ),
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                        label = { Text(stringResource(tab.label)) },
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                    )
                }
            }
        },
    ) { paddingValues ->
        if (category != null) {
            SoundsScreen(
                innerPadding = paddingValues,
                currentType = uiState.settings.noiseType,
                noises = category.types,
                onTypeSelected = { viewModel.setNoiseType(it) },
                listState = if (selectedTab == Tab.COLORS) colorListState else otherListState,
            )
        } else {
            SettingsScreen(
                innerPadding = paddingValues,
                volume = uiState.settings.volume,
                onVolumePreview = { viewModel.previewVolume(it) },
                onVolumeChanged = { viewModel.setVolume(it) },
                balance = uiState.settings.balance,
                onBalancePreview = { viewModel.previewBalance(it) },
                onBalanceChanged = { viewModel.setBalance(it) },
                sleepTimer = uiState.settings.sleepTimerMinutes,
                onSleepTimerChanged = { viewModel.setSleepTimerMinutes(it) },
                onStopTimeSelected = { viewModel.setStopTime(it) },
                isTimerRunning = uiState.isTimerRunning,
                onStartTimer = { viewModel.startTimer() },
                onPauseTimer = { viewModel.pauseTimer() },
                onCancelTimer = { viewModel.cancelTimer() },
                remainingTimeMillis = uiState.activeRemainingMillis,
                totalTimeMillis = uiState.totalTimerMillis,
                themeMode = uiState.settings.themeMode,
                onThemeModeChanged = { viewModel.setThemeMode(it) },
                isSpatialAudioEnabled = uiState.settings.isSpatialAudioEnabled,
                onSpatialAudioEnabledChanged = { viewModel.setSpatialAudioEnabled(it) },
                dailyStop = uiState.settings.dailyStop,
                onDailyStopChanged = { viewModel.setDailyStop(it) },
            )
        }
    }
}
