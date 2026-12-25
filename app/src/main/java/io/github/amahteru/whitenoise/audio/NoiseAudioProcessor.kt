package io.github.amahteru.whitenoise.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import io.github.amahteru.whitenoise.audio.generators.NoiseGenerator
import io.github.amahteru.whitenoise.audio.generators.NoiseGeneratorFactory
import io.github.amahteru.whitenoise.domain.NoiseType
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

@OptIn(UnstableApi::class)
class NoiseAudioProcessor : BaseAudioProcessor() {
    @Volatile var volume: Float = 0.5f
    @Volatile var balance: Float = 0f
    @Volatile var noiseType: NoiseType = NoiseType.WHITE
    @Volatile var isSpatialAudioEnabled: Boolean = false

    private class FadingVoice(val generator: NoiseGenerator, var baseGain: Float)

    private var currentNoiseType = noiseType
    private lateinit var currentGenerator: NoiseGenerator
    private val fadingVoices = ArrayList<FadingVoice>()
    private val random = FastRandom()

    private var crossfadeProgress = 1f
    private var crossfadeStep = 0f
    private var fadeInProgress = 0f
    private var fadeInStep = 0f
    private var lfoPhase = 0.0
    private var lfoStep = 0.0
    private var smoothing = 0f
    private var headShadowL = 0f
    private var headShadowR = 0f
    private var gainL = 0f
    private var gainR = 0f
    private var spatialMix = 0f

    private fun createGenerator(type: NoiseType) =
        NoiseGeneratorFactory.create(type, inputAudioFormat.sampleRate.toDouble())

    private fun startCrossfade(type: NoiseType) {
        val remaining = 1f - crossfadeProgress
        for (voice in fadingVoices) voice.baseGain *= remaining
        fadingVoices.add(FadingVoice(currentGenerator, crossfadeProgress))
        currentGenerator = createGenerator(type)
        currentNoiseType = type
        crossfadeProgress = 0f
    }

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat {
        if (
            inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2
        ) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        if (inputAudioFormat == AudioProcessor.AudioFormat.NOT_SET) return
        val sampleRate = inputAudioFormat.sampleRate
        crossfadeStep = 1f / (sampleRate * CROSSFADE_SECONDS)
        lfoStep = 2.0 * PI * SPATIAL_LFO_HZ / sampleRate
        smoothing = (1.0 - exp(-1.0 / (GAIN_SMOOTHING_SECONDS * sampleRate))).toFloat()
        currentNoiseType = noiseType
        currentGenerator = createGenerator(currentNoiseType)
        fadingVoices.clear()
        crossfadeProgress = 1f
        fadeInStep = 1f / (sampleRate * FADE_IN_SECONDS)
        fadeInProgress = 0f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val buffer = replaceOutputBuffer(remaining)

        val currentVolume = volume
        val currentBalance = balance
        val targetGainL = (1f - max(0f, currentBalance)) * currentVolume
        val targetGainR = (1f + min(0f, currentBalance)) * currentVolume
        val targetSpatial = if (isSpatialAudioEnabled) 1f else 0f

        inputBuffer.position(inputBuffer.position() + remaining)

        if (currentNoiseType != noiseType) startCrossfade(noiseType)

        repeat(remaining / inputAudioFormat.bytesPerFrame) {
            val centerWhite = random.nextBipolar()
            val sideWhiteL = random.nextBipolar()
            val sideWhiteR = random.nextBipolar()

            val whiteL = centerWhite * 0.8f + sideWhiteL * 0.6f
            val whiteR = centerWhite * 0.8f + sideWhiteR * 0.6f

            currentGenerator.process(whiteL, whiteR)
            var outputL = currentGenerator.outL
            var outputR = currentGenerator.outR

            if (crossfadeProgress < 1f) {
                crossfadeProgress += crossfadeStep
                if (crossfadeProgress >= 1f) {
                    crossfadeProgress = 1f
                    fadingVoices.clear()
                } else {
                    val fadeOutGain = 1f - crossfadeProgress
                    outputL *= crossfadeProgress
                    outputR *= crossfadeProgress
                    for (voice in fadingVoices) {
                        voice.generator.process(whiteL, whiteR)
                        val gain = voice.baseGain * fadeOutGain
                        outputL += voice.generator.outL * gain
                        outputR += voice.generator.outR * gain
                    }
                }
            }

            spatialMix += (targetSpatial - spatialMix) * smoothing
            if (spatialMix > 1e-4f || targetSpatial > 0f) {
                lfoPhase += lfoStep
                if (lfoPhase > 2.0 * PI) lfoPhase -= 2.0 * PI

                val lfoVal = sin(lfoPhase).toFloat()

                val levelL = 1.0f - max(0f, lfoVal * 0.25f)
                val levelR = 1.0f - max(0f, -lfoVal * 0.25f)

                val lpfCoeffL = 1.0f - max(0f, lfoVal * 0.4f)
                headShadowL = headShadowL + lpfCoeffL * (outputL - headShadowL)

                val lpfCoeffR = 1.0f - max(0f, -lfoVal * 0.4f)
                headShadowR = headShadowR + lpfCoeffR * (outputR - headShadowR)

                outputL += (headShadowL * levelL - outputL) * spatialMix
                outputR += (headShadowR * levelR - outputR) * spatialMix
            } else {
                headShadowL = outputL
                headShadowR = outputR
            }

            gainL += (targetGainL - gainL) * smoothing
            gainR += (targetGainR - gainR) * smoothing

            fadeInProgress = min(1f, fadeInProgress + fadeInStep)
            val scale = fadeInProgress * fadeInProgress * Short.MAX_VALUE
            val sampleL = (softLimit(outputL) * gainL * scale).toInt().toShort()
            val sampleR = (softLimit(outputR) * gainR * scale).toInt().toShort()
            buffer.putShort(sampleL)
            buffer.putShort(sampleR)
        }

        buffer.flip()
    }

    private companion object {
        const val CROSSFADE_SECONDS = 1.5f
        const val FADE_IN_SECONDS = 2f
        const val SPATIAL_LFO_HZ = 0.05
        const val GAIN_SMOOTHING_SECONDS = 0.02
        const val LIMIT_KNEE = 0.8f

        fun softLimit(x: Float): Float {
            val magnitude = abs(x)
            if (magnitude <= LIMIT_KNEE) return x
            val headroom = 1f - LIMIT_KNEE
            val limited = LIMIT_KNEE + headroom * tanh((magnitude - LIMIT_KNEE) / headroom)
            return if (x < 0f) -limited else limited
        }
    }
}
