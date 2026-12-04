package io.github.amahteru.whitenoise.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (selectedTab) {
                            0 -> "颜色噪音"
                            1 -> "其他声音"
                            else -> "设置"
                        }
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
                        contentDescription = if (uiState.isPlaying) "暂停" else "播放",
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    icon = {
                        Icon(painterResource(R.drawable.ic_palette), contentDescription = "颜色")
                    },
                    label = { Text("颜色") },
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                )
                NavigationBarItem(
                    icon = {
                        Icon(painterResource(R.drawable.ic_forest), contentDescription = "其他")
                    },
                    label = { Text("其他") },
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                )
                NavigationBarItem(
                    icon = {
                        Icon(painterResource(R.drawable.ic_settings), contentDescription = "设置")
                    },
                    label = { Text("设置") },
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                )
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
