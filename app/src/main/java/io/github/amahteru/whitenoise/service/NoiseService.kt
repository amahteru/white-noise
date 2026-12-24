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
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.PlaybackException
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
import io.github.amahteru.whitenoise.domain.DailyStopSchedule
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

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
        const val SET_LIVE_VOLUME = "SET_LIVE_VOLUME"
        const val SET_LIVE_BALANCE = "SET_LIVE_BALANCE"
        const val EXTRA_VALUE = "value"

        private const val RESUME_AFTER_DISCONNECT_WINDOW_MILLIS = 5 * 60_000L
        private const val DEVICE_SETTLE_MILLIS = 1_000L
        private const val FADE_IN_MILLIS = 1_000L
        private const val FADE_OUT_MILLIS = 500L
        private const val VOLUME_STEP_MILLIS = 20L
        private const val STOP_FADE_MILLIS = 60_000L
        private const val STOP_POLL_MILLIS = 1_000L
        private const val SILENCE_DURATION_US = 365L * 24 * 60 * 60 * 1_000_000

        private val CUSTOM_ACTIONS = listOf(SET_LIVE_VOLUME, SET_LIVE_BALANCE)

        private val SEEK_COMMANDS =
            intArrayOf(
                Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_BACK,
                Player.COMMAND_SEEK_FORWARD,
            )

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
    private var dailyStop = DailyStopSchedule()
    private var dailyStopAt = Long.MAX_VALUE
    private var dailyStopFadeMillis = STOP_FADE_MILLIS
    private var reconnectDeadline = 0L
    private var shouldPlay = false
    private var fadeJob: Job? = null

    private val audioDeviceCallback =
        object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                if (addedDevices.none { it.isExternal() }) return

                serviceScope.launch {
                    delay(DEVICE_SETTLE_MILLIS)
                    val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                    if (
                        SystemClock.elapsedRealtime() < reconnectDeadline &&
                            outputs.any { it.isExternal() }
                    ) {
                        mediaSession.player.play()
                        isMutedByCall = audioManager.mode in CALL_MODES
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
                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    if (
                        shouldPlay &&
                            reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY
                    ) {
                        shouldPlay = false
                        isMutedByCall = false
                        val untilStopFade = untilDailyStop() - STOP_FADE_MILLIS
                        reconnectDeadline =
                            SystemClock.elapsedRealtime() +
                                untilStopFade.coerceAtMost(RESUME_AFTER_DISCONNECT_WINDOW_MILLIS)

                        fadeJob?.cancel()
                    }
                }

                override fun onPlayerError(error: PlaybackException) = fadeOutAndPause()
            }
        )

        val sessionCallback =
            object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult {
                    val result =
                        MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                    if (controller.packageName == packageName || controller.isTrusted) {
                        result.setAvailableSessionCommands(
                            MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                                .buildUpon()
                                .apply {
                                    CUSTOM_ACTIONS.forEach { add(SessionCommand(it, Bundle.EMPTY)) }
                                }
                                .build()
                        )
                    }
                    return result.build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle,
                ): ListenableFuture<SessionResult> {
                    when (customCommand.customAction) {
                        SET_LIVE_VOLUME -> noiseProcessor.volume = args.getFloat(EXTRA_VALUE)
                        SET_LIVE_BALANCE -> noiseProcessor.balance = args.getFloat(EXTRA_VALUE)
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            }

        val sessionPlayer =
            object : ForwardingSimpleBasePlayer(player) {
                override fun getState(): State {
                    val state = super.getState()
                    return state
                        .buildUpon()
                        .setAvailableCommands(
                            state.availableCommands.buildUpon().removeAll(*SEEK_COMMANDS).build()
                        )
                        .setPlayWhenReady(shouldPlay, state.playWhenReadyChangeReason)
                        .build()
                }

                override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
                    if (playWhenReady) resumePlaybackWithFade() else fadeOutAndPause()
                    return Futures.immediateVoidFuture()
                }

                override fun handleStop(): ListenableFuture<*> {
                    fadeOutAndPause(andThen = player::stop)
                    return Futures.immediateVoidFuture()
                }
            }

        mediaSession =
            MediaSession.Builder(this, sessionPlayer).setCallback(sessionCallback).build()

        serviceScope.launch {
            val settings = settingsDataStore.settings
            val initial = settings.first()

            noiseProcessor.volume = initial.volume
            noiseProcessor.noiseType = initial.noiseType
            noiseProcessor.balance = initial.balance
            noiseProcessor.isSpatialAudioEnabled = initial.isSpatialAudioEnabled

            player.setMediaSource(SilenceMediaSource(SILENCE_DURATION_US))
            playerReady.complete(Unit)

            fun <T> applySetting(select: (Settings) -> T, apply: (T) -> Unit) = launch {
                settings.map(select).distinctUntilChanged().collect { apply(it) }
            }
            applySetting(Settings::volume) { noiseProcessor.volume = it }
            applySetting(Settings::noiseType) { noiseProcessor.noiseType = it }
            applySetting(Settings::balance) { noiseProcessor.balance = it }
            applySetting(Settings::dailyStop) {
                dailyStop = it
                scheduleDailyStop()
                refreshVolume()
            }
            applySetting(Settings::isSpatialAudioEnabled) {
                noiseProcessor.isSpatialAudioEnabled = it
            }

            launch(Dispatchers.Main.immediate) {
                timerManager.timerEvents.collect { event ->
                    when (event) {
                        TimerEvent.TIMER_UPDATED -> refreshVolume()
                        TimerEvent.TIMER_FINISHED -> mediaSession.player.pause()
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

    private fun handleCallState(isCallActive: Boolean) {
        when {
            isCallActive && player.playWhenReady && shouldPlay -> isMutedByCall = true
            !isCallActive && isMutedByCall -> isMutedByCall = false
            else -> return
        }
        fadeToTargetVolume()
    }

    private fun fadeOutAndPause(andThen: () -> Unit = {}) {
        fadeJob?.cancel()
        isMutedByCall = false
        reconnectDeadline = 0L
        shouldPlay = false
        fadeJob = serviceScope.launch {
            rampVolume(FADE_OUT_MILLIS, target = { 0f })
            player.pause()
            andThen()
        }
    }

    private fun resumePlaybackWithFade() {
        timerManager.cancelIfExpired()
        scheduleDailyStop()
        fadeJob?.cancel()
        shouldPlay = true
        reconnectDeadline = 0L
        isMutedByCall = false
        if (player.playWhenReady && player.playbackState == Player.STATE_READY) {
            fadeToTargetVolume()
            return
        }
        fadeJob = serviceScope.launch {
            playerReady.await()
            player.volume = 0f
            flushPlayerBuffer()
            player.prepare()
            player.play()
            followTargetVolume()
        }
    }

    private fun scheduleDailyStop() {
        dailyStopAt = dailyStop.nextStopAt(System.currentTimeMillis()) ?: Long.MAX_VALUE
        dailyStopFadeMillis = untilDailyStop().coerceIn(1L, STOP_FADE_MILLIS)
    }

    private fun untilDailyStop(): Long = dailyStopAt - System.currentTimeMillis()

    private fun targetVolume(): Float = if (isMutedByCall) 0f else stopFadeLevel()

    private fun stopFadeLevel(): Float {
        val dailyStopLevel = untilDailyStop().toFloat() / dailyStopFadeMillis
        val timerLevel =
            if (timerManager.isTimerRunning.value) {
                timerManager.currentRemainingMillis().toFloat() / timerFadeMillis()
            } else {
                1f
            }
        return minOf(dailyStopLevel, timerLevel).coerceIn(0f, 1f)
    }

    private fun timerFadeMillis(): Long =
        timerManager.totalTimerMillis.value.takeIf { it > 0L }?.coerceAtMost(STOP_FADE_MILLIS)
            ?: STOP_FADE_MILLIS

    private fun refreshVolume() {
        if (player.isPlaying && shouldPlay) fadeToTargetVolume()
    }

    private fun fadeToTargetVolume() {
        fadeJob?.cancel()
        fadeJob = serviceScope.launch { followTargetVolume() }
    }

    private suspend fun followTargetVolume() {
        rampVolume(if (isMutedByCall) FADE_OUT_MILLIS else FADE_IN_MILLIS, ::targetVolume)
        while (untilDailyStop() > 0L) {
            if (stopFadeLevel() < 1f) {
                player.volume = targetVolume()
                delay(VOLUME_STEP_MILLIS)
            } else {
                scheduleDailyStop()
                delay(STOP_POLL_MILLIS)
            }
        }
        mediaSession.player.pause()
    }

    private suspend fun rampVolume(durationMs: Long, target: () -> Float) {
        val from = player.volume
        val start = SystemClock.uptimeMillis()
        do {
            val ramp =
                ((SystemClock.uptimeMillis() - start).toFloat() / durationMs).coerceIn(0f, 1f)
            player.volume = from + (target() - from) * ramp
            delay(VOLUME_STEP_MILLIS)
        } while (ramp < 1f)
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
