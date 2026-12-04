package io.github.amahteru.whitenoise.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.amahteru.whitenoise.data.SettingsDataStore
import io.github.amahteru.whitenoise.domain.DailyStopSchedule
import io.github.amahteru.whitenoise.domain.NoiseType
import io.github.amahteru.whitenoise.domain.Settings
import io.github.amahteru.whitenoise.domain.ThemeMode
import io.github.amahteru.whitenoise.domain.TimerManager
import io.github.amahteru.whitenoise.service.NoiseService
import io.github.amahteru.whitenoise.service.sendFadePlayPause
import io.github.amahteru.whitenoise.service.sendLiveValue
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlin.math.ceil
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NoiseUiState(
    val settings: Settings = Settings(),
    val isPlaying: Boolean = false,
    val activeRemainingMillis: Long = 0L,
    val totalTimerMillis: Long = 0L,
    val isTimerRunning: Boolean = false,
    val isLoading: Boolean = true,
)

@HiltViewModel
class NoiseViewModel
@Inject
constructor(private val dataStore: SettingsDataStore, private val timerManager: TimerManager) :
    ViewModel() {
    private var mediaController: MediaController? = null

    private val _isPlaying = MutableStateFlow(false)

    val uiState: StateFlow<NoiseUiState> =
        combine(
                dataStore.settings,
                _isPlaying,
                timerManager.activeRemainingMillis,
                timerManager.totalTimerMillis,
                timerManager.isTimerRunning,
            ) { settings, isPlaying, remaining, total, isTimerRunning ->
                NoiseUiState(
                    settings = settings,
                    isPlaying = isPlaying,
                    activeRemainingMillis = remaining,
                    totalTimerMillis = total,
                    isTimerRunning = isTimerRunning,
                    isLoading = false,
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = NoiseUiState(isLoading = true),
            )

    private val playerListener =
        object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
            }
        }

    fun setMediaController(controller: MediaController?) {
        mediaController?.removeListener(playerListener)
        mediaController = controller
        controller?.addListener(playerListener)
        _isPlaying.value = controller?.isPlaying == true
    }

    override fun onCleared() {
        setMediaController(null)
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return

        val wasPlaying = _isPlaying.value
        _isPlaying.value = !wasPlaying

        controller.sendFadePlayPause(play = !wasPlaying)
    }

    fun previewVolume(volume: Float) {
        mediaController?.sendLiveValue(NoiseService.SET_LIVE_VOLUME, volume)
    }

    fun previewBalance(balance: Float) {
        mediaController?.sendLiveValue(NoiseService.SET_LIVE_BALANCE, balance)
    }

    fun setVolume(volume: Float) {
        viewModelScope.launch { dataStore.saveVolume(volume) }
    }

    fun setBalance(balance: Float) {
        viewModelScope.launch { dataStore.saveBalance(balance) }
    }

    fun setNoiseType(type: NoiseType) {
        viewModelScope.launch { dataStore.saveNoiseType(type) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        timerManager.setDuration(minutes.minutes.inWholeMilliseconds)
        viewModelScope.launch { dataStore.saveSleepTimer(minutes) }
    }

    fun setStopTime(time: LocalTime) {
        val now = ZonedDateTime.now()
        val today = now.with(time)
        val target = if (today.isAfter(now)) today else today.plusDays(1)
        val millis = ChronoUnit.MILLIS.between(now, target)
        timerManager.setDuration(millis)
        val minutes = ceil(millis.toDouble() / 1.minutes.inWholeMilliseconds).toInt()
        viewModelScope.launch { dataStore.saveSleepTimer(minutes) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { dataStore.saveThemeMode(mode) }
    }

    fun setSpatialAudioEnabled(enabled: Boolean) {
        viewModelScope.launch { dataStore.saveSpatialAudio(enabled) }
    }

    fun setDailyStop(schedule: DailyStopSchedule) {
        viewModelScope.launch { dataStore.saveDailyStop(schedule) }
    }

    fun startTimer() {
        timerManager.startOrResume(
            uiState.value.settings.sleepTimerMinutes.minutes.inWholeMilliseconds
        )
    }

    fun pauseTimer() {
        timerManager.pauseTimer()
    }

    fun cancelTimer() {
        timerManager.cancelTimer()
    }
}
