package io.github.amahteru.whitenoise.service

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Bundle
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.SilenceMediaSource
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import io.github.amahteru.whitenoise.audio.NoiseAudioProcessor
import io.github.amahteru.whitenoise.data.SettingsDataStore
import io.github.amahteru.whitenoise.domain.Settings
import io.github.amahteru.whitenoise.domain.TimerEvent
import io.github.amahteru.whitenoise.domain.TimerManager
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

fun MediaController.sendFadePlayPause(play: Boolean) {
    val action = if (play) NoiseService.PLAY_WITH_FADE else NoiseService.PAUSE_WITH_FADE
    sendCustomCommand(SessionCommand(action, Bundle.EMPTY), Bundle.EMPTY)
}

fun MediaController.sendLiveValue(action: String, value: Float) {
    sendCustomCommand(
        SessionCommand(action, Bundle.EMPTY),
        Bundle().apply { putFloat(NoiseService.EXTRA_VALUE, value) },
    )
}

@OptIn(UnstableApi::class)
@AndroidEntryPoint
class NoiseService : MediaSessionService() {
    companion object {
        const val PLAY_WITH_FADE = "PLAY_WITH_FADE"
        const val PAUSE_WITH_FADE = "PAUSE_WITH_FADE"
        const val SET_LIVE_VOLUME = "SET_LIVE_VOLUME"
        const val SET_LIVE_BALANCE = "SET_LIVE_BALANCE"
        const val EXTRA_VALUE = "value"

        private const val RESUME_AFTER_DISCONNECT_WINDOW_MILLIS = 5 * 60_000L
        private const val DEVICE_SETTLE_MILLIS = 1_000L
        private const val FADE_IN_MILLIS = 1_000L
        private const val FADE_OUT_MILLIS = 500L
        private const val VOLUME_STEP_MILLIS = 20L
        private const val DAILY_STOP_MIN_POLL_MILLIS = 1_000L
        private const val DAILY_STOP_MAX_POLL_MILLIS = 15_000L
        private const val SILENCE_DURATION_US = 365L * 24 * 60 * 60 * 1_000_000

        private val CUSTOM_ACTIONS =
            listOf(PLAY_WITH_FADE, PAUSE_WITH_FADE, SET_LIVE_VOLUME, SET_LIVE_BALANCE)

        private val EXTERNAL_OUTPUT_TYPES =
            setOf(
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_HEARING_AID,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
            )

        private val CALL_MODES =
            setOf(
                AudioManager.MODE_IN_CALL,
                AudioManager.MODE_RINGTONE,
                AudioManager.MODE_IN_COMMUNICATION,
            )
    }

    @Inject lateinit var settingsDataStore: SettingsDataStore
    @Inject lateinit var timerManager: TimerManager

    private lateinit var mediaSession: MediaSession
    private lateinit var player: ExoPlayer
    private val noiseProcessor = NoiseAudioProcessor()

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val playerReady = CompletableDeferred<Unit>()
    private val audioManager by lazy { getSystemService(AudioManager::class.java) }
    private val modeListener = AudioManager.OnModeChangedListener { mode ->
        handleCallState(mode in CALL_MODES)
    }
    private var isMutedByCall = false
    private var isPausedByDeviceDisconnect = false
    private var deviceDisconnectedAt = 0L
    private var isPausing = false
    private var fadeJob: Job? = null

    private val audioDeviceCallback =
        object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                if (!isPausedByDeviceDisconnect || addedDevices.none { it.isExternal() }) return
                isPausedByDeviceDisconnect = false
                val elapsed = SystemClock.elapsedRealtime() - deviceDisconnectedAt
                if (elapsed > RESUME_AFTER_DISCONNECT_WINDOW_MILLIS) return

                fadeJob?.cancel()
                fadeJob = serviceScope.launch {
                    delay(DEVICE_SETTLE_MILLIS)
                    val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                    if (outputs.any { it.isExternal() }) {
                        resumePlaybackWithFade(mutedByCall = audioManager.mode in CALL_MODES)
                    } else {
                        isPausedByDeviceDisconnect = true
                    }
                }
            }
        }

    private fun AudioDeviceInfo.isExternal() = type in EXTERNAL_OUTPUT_TYPES

    override fun onCreate() {
        super.onCreate()

        val renderersFactory =
            object : DefaultRenderersFactory(this) {
                override fun buildAudioSink(
                    context: Context,
                    enableFloatOutput: Boolean,
                    enableAudioTrackPlaybackParams: Boolean,
                ): AudioSink =
                    DefaultAudioSink.Builder(context)
                        .setAudioProcessors(arrayOf(noiseProcessor))
                        .build()
            }

        player =
            ExoPlayer.Builder(this, renderersFactory)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .setUsage(C.USAGE_MEDIA)
                        .build(),
                    false,
                )
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build()

        player.addListener(
            object : Player.Listener {
                private var wasPlayWhenReady = false

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    if (
                        wasPlayWhenReady &&
                            !isPausing &&
                            reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY
                    ) {
                        isMutedByCall = false
                        isPausedByDeviceDisconnect = true
                        deviceDisconnectedAt = SystemClock.elapsedRealtime()

                        fadeJob?.cancel()
                    } else if (
                        playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST
                    ) {
                        isPausedByDeviceDisconnect = false
                    }
                    wasPlayWhenReady = playWhenReady
                }
            }
        )

        val sessionCallback =
            object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult {
                    if (controller.packageName != packageName && !controller.isTrusted) {
                        return MediaSession.ConnectionResult.AcceptedResultBuilder(
                                session,
                                controller,
                            )
                            .build()
                    }
                    val availableCommands =
                        MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                            .buildUpon()
                            .apply {
                                CUSTOM_ACTIONS.forEach { add(SessionCommand(it, Bundle.EMPTY)) }
                            }
                            .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                        .setAvailableSessionCommands(availableCommands)
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle,
                ): ListenableFuture<SessionResult> {
                    when (customCommand.customAction) {
                        PLAY_WITH_FADE -> resumePlaybackWithFade()
                        PAUSE_WITH_FADE -> fadeOutAndPause()
                        SET_LIVE_VOLUME -> noiseProcessor.volume = args.getFloat(EXTRA_VALUE)
                        SET_LIVE_BALANCE -> noiseProcessor.balance = args.getFloat(EXTRA_VALUE)
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            }

        val sessionPlayer =
            object : ForwardingPlayer(player) {
                override fun play() = resumePlaybackWithFade()

                override fun pause() = fadeOutAndPause()

                override fun stop() {
                    fadeOutAndPause()
                    super.stop()
                }

                override fun setPlayWhenReady(playWhenReady: Boolean) =
                    if (playWhenReady) play() else pause()
            }

        mediaSession =
            MediaSession.Builder(this, sessionPlayer).setCallback(sessionCallback).build()

        serviceScope.launch {
            val settings = settingsDataStore.settings
            val initial = settings.first()

            noiseProcessor.volume = initial.volume
            noiseProcessor.initialize(initial.noiseType)
            noiseProcessor.balance = initial.balance
            noiseProcessor.isSpatialAudioEnabled = initial.isSpatialAudioEnabled

            player.setMediaSource(SilenceMediaSource(SILENCE_DURATION_US))
            playerReady.complete(Unit)

            fun <T> applySetting(select: (Settings) -> T, apply: (T) -> Unit) = launch {
                settings.map(select).distinctUntilChanged().collect {
                    apply(it)
                    flushPlayerBufferIfNotPlaying()
                }
            }
            applySetting(Settings::volume) { noiseProcessor.volume = it }
            applySetting(Settings::noiseType) {
                noiseProcessor.forceImmediateSwitch = !player.isPlaying
                noiseProcessor.noiseType = it
            }
            applySetting(Settings::balance) { noiseProcessor.balance = it }
            applySetting(Settings::isSpatialAudioEnabled) {
                noiseProcessor.isSpatialAudioEnabled = it
            }

            launch {
                timerManager.timerEvents.collect { event ->
                    when (event) {
                        TimerEvent.TIMER_UPDATED -> {
                            if (player.isPlaying && !isPausing) fadeToTargetVolume()
                        }
                        TimerEvent.TIMER_FINISHED -> fadeOutAndPause()
                    }
                }
            }

            launch {
                settings
                    .map { it.dailyStop }
                    .distinctUntilChanged()
                    .collectLatest { schedule ->
                        var handledStopAt = 0L
                        while (true) {
                            val now = System.currentTimeMillis()
                            val stopAt = schedule.nextStopAt(now) ?: break
                            val untilStop = stopAt - now
                            val timerEndsFirst =
                                timerManager.isTimerRunning.value &&
                                    timerManager.currentRemainingMillis() <= untilStop
                            if (
                                untilStop <= TimerManager.FADE_WINDOW_MILLIS &&
                                    stopAt != handledStopAt &&
                                    (player.isPlaying && !isPausing ||
                                        isPausedByDeviceDisconnect) &&
                                    !timerEndsFirst
                            ) {
                                handledStopAt = stopAt
                                timerManager.startTimer(untilStop)
                            }
                            delay(
                                (untilStop - TimerManager.FADE_WINDOW_MILLIS).coerceIn(
                                    DAILY_STOP_MIN_POLL_MILLIS,
                                    DAILY_STOP_MAX_POLL_MILLIS,
                                )
                            )
                        }
                    }
            }
        }

        audioManager.registerAudioDeviceCallback(audioDeviceCallback, null)
        audioManager.addOnModeChangedListener(mainExecutor, modeListener)
    }

    private fun flushPlayerBuffer() {
        player.seekTo(if (player.currentPosition == 0L) 1L else 0L)
    }

    private fun flushPlayerBufferIfNotPlaying() {
        if (!player.isPlaying) flushPlayerBuffer()
    }

    private fun handleCallState(isCallActive: Boolean) {
        when {
            isCallActive && player.playWhenReady && !isPausing -> isMutedByCall = true
            !isCallActive && isMutedByCall -> isMutedByCall = false
            else -> return
        }
        fadeToTargetVolume()
    }

    private fun fadeOutAndPause() {
        fadeJob?.cancel()
        isMutedByCall = false
        isPausedByDeviceDisconnect = false
        isPausing = true
        fadeJob = serviceScope.launch {
            rampVolume(FADE_OUT_MILLIS, target = { 0f })
            player.pause()
            isPausing = false
        }
    }

    private fun resumePlaybackWithFade(mutedByCall: Boolean = false) {
        fadeJob?.cancel()
        isPausing = false
        isMutedByCall = mutedByCall
        if (player.playWhenReady && player.playbackState == Player.STATE_READY) {
            fadeToTargetVolume()
            return
        }
        fadeJob = serviceScope.launch {
            playerReady.await()
            player.volume = 0f
            flushPlayerBuffer()
            if (
                player.playbackState == Player.STATE_IDLE ||
                    player.playbackState == Player.STATE_ENDED ||
                    player.playerError != null
            ) {
                player.prepare()
            }
            player.play()
            followTargetVolume()
        }
    }

    private fun targetVolume(): Float {
        if (isMutedByCall) return 0f
        if (!timerManager.isTimerRunning.value) return 1f
        return (timerManager.currentRemainingMillis().toFloat() / fadeWindowMillis()).coerceIn(
            0f,
            1f,
        )
    }

    private fun isInTimerFade(): Boolean =
        timerManager.isTimerRunning.value &&
            timerManager.currentRemainingMillis() in 1L..fadeWindowMillis()

    private fun fadeWindowMillis(): Long =
        timerManager.totalTimerMillis.value
            .takeIf { it > 0L }
            ?.coerceAtMost(TimerManager.FADE_WINDOW_MILLIS) ?: TimerManager.FADE_WINDOW_MILLIS

    private fun fadeToTargetVolume() {
        fadeJob?.cancel()
        fadeJob = serviceScope.launch { followTargetVolume() }
    }

    private suspend fun followTargetVolume() =
        rampVolume(
            if (isMutedByCall) FADE_OUT_MILLIS else FADE_IN_MILLIS,
            target = ::targetVolume,
            holdWhile = ::isInTimerFade,
        )

    private suspend fun rampVolume(
        durationMs: Long,
        target: () -> Float,
        holdWhile: () -> Boolean = { false },
    ) {
        val from = player.volume
        val start = SystemClock.uptimeMillis()
        do {
            val ramp =
                ((SystemClock.uptimeMillis() - start).toFloat() / durationMs).coerceIn(0f, 1f)
            player.volume = from + (target() - from) * ramp
            delay(VOLUME_STEP_MILLIS)
        } while (ramp < 1f || holdWhile())
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession =
        mediaSession

    override fun onDestroy() {
        audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        audioManager.removeOnModeChangedListener(modeListener)
        mediaSession.release()
        player.release()
        serviceScope.cancel()
        super.onDestroy()
    }
}
