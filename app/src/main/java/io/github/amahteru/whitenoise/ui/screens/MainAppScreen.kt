package io.github.amahteru.whitenoise.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.amahteru.whitenoise.R
import io.github.amahteru.whitenoise.ui.NoiseCategory
import io.github.amahteru.whitenoise.ui.NoiseUiState
import io.github.amahteru.whitenoise.ui.NoiseViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(uiState: NoiseUiState, viewModel: NoiseViewModel) {
    val context = LocalContext.current

    var hasNotificationPermission by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
            onResult = { isGranted ->
                hasNotificationPermission = isGranted
                viewModel.togglePlayPause()
            },
        )

    fun onPlayPauseClicked() {
        if (!hasNotificationPermission) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        viewModel.togglePlayPause()
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val colorListState = rememberLazyListState()
    val otherListState = rememberLazyListState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            when (selectedTab) {
                                0 -> R.string.title_colors
                                1 -> R.string.title_others
                                else -> R.string.nav_settings
                            }
                        )
                    )
                }
            )
        },
        floatingActionButton = {
            if (selectedTab == 0 || selectedTab == 1) {
                FloatingActionButton(onClick = { onPlayPauseClicked() }) {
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
                listOf(
                        R.drawable.ic_palette to R.string.nav_colors,
                        R.drawable.ic_forest to R.string.nav_others,
                        R.drawable.ic_settings to R.string.nav_settings,
                    )
                    .forEachIndexed { index, (icon, label) ->
                        NavigationBarItem(
                            icon = { Icon(painterResource(icon), contentDescription = null) },
                            label = { Text(stringResource(label)) },
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                        )
                    }
            }
        },
    ) { paddingValues ->
        if (selectedTab == 0 || selectedTab == 1) {
            SoundsScreen(
                innerPadding = paddingValues,
                currentType = uiState.settings.noiseType,
                noises =
                    if (selectedTab == 0) NoiseCategory.COLOR.types else NoiseCategory.OTHER.types,
                onTypeSelected = { viewModel.setNoiseType(it) },
                listState = if (selectedTab == 0) colorListState else otherListState,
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
