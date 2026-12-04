package io.github.amahteru.whitenoise.audio.generators

import io.github.amahteru.whitenoise.audio.FastRandom
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

internal class CampfireGenerator(sampleRate: Double) : NoiseGenerator() {
    private val rumbleCoefficient = svfCoefficient(150.0, sampleRate)
    private val crackleCoefficient = svfCoefficient(4000.0, sampleRate)
    private val crackleDecay = exp(-1.0 / (0.0045 * sampleRate))
    private val loudPopThreshold = 1f - (1.764 / sampleRate).toFloat()
    private val softPopThreshold = 1f - (8.82 / sampleRate).toFloat()

    private val brownL = OnePoleLowpass(exp(-2.0 * PI * 139.0 / sampleRate))
    private val brownR = OnePoleLowpass(exp(-2.0 * PI * 139.0 / sampleRate))
    private val rumbleL = StateVariableFilter(1.0)
    private val rumbleR = StateVariableFilter(1.0)
    private val crackleL = StateVariableFilter(1.0)
    private val crackleR = StateVariableFilter(1.0)
    private val flicker = Phasor(0.5, sampleRate)
    private val random = FastRandom()
    private var crackleEnvL = 0.0
    private var crackleEnvR = 0.0

    override fun reset() {
        brownL.reset()
        brownR.reset()
        rumbleL.reset()
        rumbleR.reset()
        crackleL.reset()
        crackleR.reset()
        flicker.reset()
        crackleEnvL = 0.0
        crackleEnvR = 0.0
    }

    private fun nextCrackle(envelope: Double): Double {
        val roll = random.nextUnit()
        val triggered =
            when {
                roll > loudPopThreshold -> 0.5 + random.nextUnit() * 0.4
                roll > softPopThreshold -> 0.1 + random.nextUnit() * 0.1
                else -> envelope
            }
        return triggered * crackleDecay
    }

    override fun process(whiteL: Float, whiteR: Float) {
        val wL = whiteL.toDouble()
        val wR = whiteR.toDouble()
        val bL = brownL.process(wL)
        val bR = brownR.process(wR)

        val rumbleAmp = (smoothWave(flicker.next()) * 0.4 + 0.6) * 5.0
        rumbleL.process(bL * rumbleAmp, rumbleCoefficient)
        rumbleR.process(bR * rumbleAmp, rumbleCoefficient)

        crackleEnvL = nextCrackle(crackleEnvL)
        crackleEnvR = nextCrackle(crackleEnvR)
        crackleL.process(crackleEnvL * (wL * 0.6 + bL * 0.4), crackleCoefficient)
        crackleR.process(crackleEnvR * (wR * 0.6 + bR * 0.4), crackleCoefficient)

        outL = (rumbleL.lowpass + crackleL.lowpass * 0.4).toFloat().coerceIn(-1f, 1f)
        outR = (rumbleR.lowpass + crackleR.lowpass * 0.4).toFloat().coerceIn(-1f, 1f)
    }

    private companion object {
        fun svfCoefficient(hz: Double, sampleRate: Double) =
            2.0 * sin(PI * hz.coerceAtMost(sampleRate * 0.45) / sampleRate)
    }
}
