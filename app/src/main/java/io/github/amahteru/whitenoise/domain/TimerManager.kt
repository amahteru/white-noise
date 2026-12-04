package io.github.amahteru.whitenoise.domain

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import io.github.amahteru.whitenoise.data.SettingsDataStore

enum class TimerEvent {
    TIMER_UPDATED,
    TIMER_FINISHED
}

@Singleton
class TimerManager @Inject constructor(private val settingsDataStore: SettingsDataStore) {
    companion object {
        const val FADE_OUT_MILLIS = 60_000L
    }

    private val _activeRemainingMillis = MutableStateFlow(0L)
    val activeRemainingMillis = _activeRemainingMillis.asStateFlow()

    private val _totalTimerMillis = MutableStateFlow(0L)
    val totalTimerMillis = _totalTimerMillis.asStateFlow()

    private val _isTimerRunning = MutableStateFlow(false)
    val isTimerRunning = _isTimerRunning.asStateFlow()

    private val _timerEvents =
        MutableSharedFlow<TimerEvent>(
            extraBufferCapacity = 8,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )
    val timerEvents = _timerEvents.asSharedFlow()

    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var tickerJob: Job? = null
    private var endTimeMillis = 0L

    init {
        scope.launch { restore() }
    }

    fun currentRemainingMillis(): Long {
        if (!_isTimerRunning.value) return _activeRemainingMillis.value
        return (endTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    fun startTimer(durationMs: Long) = start(durationMs, keepTotal = false)

    fun startOrResume(durationMs: Long) {
        if (_isTimerRunning.value) return
        val pausedRemaining = _activeRemainingMillis.value
        if (pausedRemaining > 0L) {
            start(pausedRemaining, keepTotal = true)
        } else {
            start(durationMs, keepTotal = false)
        }
    }

    fun setDuration(durationMs: Long) {
        val hasTimer = _isTimerRunning.value || _activeRemainingMillis.value > 0L
        when {
            !hasTimer -> Unit
            durationMs <= 0L -> cancelTimer()
            _isTimerRunning.value -> start(durationMs, keepTotal = false)
            else -> setPausedDuration(durationMs)
        }
    }

    fun pauseTimer() {
        if (!_isTimerRunning.value) return
        tickerJob?.cancel()
        val remaining = currentRemainingMillis()
        _isTimerRunning.value = false
        _activeRemainingMillis.value = remaining
        persist(endTime = 0L, remaining = remaining)
        _timerEvents.tryEmit(TimerEvent.TIMER_UPDATED)
    }

    fun cancelTimer() {
        tickerJob?.cancel()
        clearTimer()
        _timerEvents.tryEmit(TimerEvent.TIMER_UPDATED)
    }

    private fun start(durationMs: Long, keepTotal: Boolean) {
        if (durationMs <= 0L) return
        val newTotal = if (keepTotal && _totalTimerMillis.value > 0L) null else durationMs
        newTotal?.let { _totalTimerMillis.value = it }
        val endTime = System.currentTimeMillis() + durationMs
        startTicker(endTime)
        persist(endTime = endTime, remaining = 0L, totalMillis = newTotal)
        _timerEvents.tryEmit(TimerEvent.TIMER_UPDATED)
    }

    private fun setPausedDuration(durationMs: Long) {
        _totalTimerMillis.value = durationMs
        _activeRemainingMillis.value = durationMs
        persist(endTime = 0L, remaining = durationMs, totalMillis = durationMs)
    }

    private fun clearTimer() {
        _activeRemainingMillis.value = 0L
        _totalTimerMillis.value = 0L
        _isTimerRunning.value = false
        persist(endTime = 0L, remaining = 0L, totalMillis = 0L)
    }

    private fun persist(endTime: Long, remaining: Long, totalMillis: Long? = null) {
        scope.launch { settingsDataStore.saveTimerState(endTime, remaining, totalMillis) }
    }

    private suspend fun restore() {
        val total = settingsDataStore.totalTimerMillisFlow.first()
        val endTime = settingsDataStore.timerEndTimeFlow.first()
        val remaining = settingsDataStore.timerRemainingFlow.first()

        if (_isTimerRunning.value || _totalTimerMillis.value > 0L) return

        when {
            endTime > System.currentTimeMillis() -> {
                _totalTimerMillis.value = total
                startTicker(endTime)
            }
            endTime > 0L -> clearTimer()
            remaining > 0L -> {
                _totalTimerMillis.value = total
                _activeRemainingMillis.value = remaining
            }
        }
    }

    private fun startTicker(endTime: Long) {
        tickerJob?.cancel()
        endTimeMillis = endTime
        _isTimerRunning.value = true

        tickerJob =
            scope.launch {
                var fadeTriggered = false
                while (true) {
                    val remaining = endTime - System.currentTimeMillis()
                    if (remaining <= 0L) {
                        clearTimer()
                        _timerEvents.tryEmit(TimerEvent.TIMER_FINISHED)
                        break
                    }
                    _activeRemainingMillis.value = remaining
                    if (!fadeTriggered && remaining <= FADE_OUT_MILLIS) {
                        fadeTriggered = true
                        _timerEvents.tryEmit(TimerEvent.TIMER_UPDATED)
                    }
                    delay(1000)
                }
            }
    }
}
