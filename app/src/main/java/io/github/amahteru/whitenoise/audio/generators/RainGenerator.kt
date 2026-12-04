package io.github.amahteru.whitenoise.audio.generators

import kotlin.math.PI

internal class RainGenerator(sampleRate: Double) : NoiseGenerator() {
    private val piOverSampleRate = PI / sampleRate
    private val pinkL = PinkFilter()
    private val pinkR = PinkFilter()
    private val rumbleL = StateVariableFilter(1.2)
    private val rumbleR = StateVariableFilter(1.2)
    private val sizzleL = StateVariableFilter(1.2)
    private val sizzleR = StateVariableFilter(1.2)
    private val gust = Phasor(0.02, sampleRate)

    override fun reset() {
        pinkL.reset()
        pinkR.reset()
        rumbleL.reset()
        rumbleR.reset()
        sizzleL.reset()
        sizzleR.reset()
        gust.reset()
    }

    override fun process(whiteL: Float, whiteR: Float) {
        val inL = pinkL.process(whiteL.toDouble()) * 0.11
        val inR = pinkR.process(whiteR.toDouble()) * 0.11
        val gustLevel = smoothWave(gust.next())

        val rumbleCoefficient = 2.0 * (800.0 + gustLevel * 500.0) * piOverSampleRate
        rumbleL.process(inL, rumbleCoefficient)
        rumbleR.process(inR, rumbleCoefficient)

        val sizzleCoefficient = 2.0 * (2500.0 - gustLevel * 400.0) * piOverSampleRate
        sizzleL.process(inL, sizzleCoefficient)
        sizzleR.process(inR, sizzleCoefficient)

        val swell = 0.85 + gustLevel * 0.15
        outL = ((rumbleL.lowpass * 1.2 + sizzleL.highpass * 0.3) * swell).toFloat().coerceIn(-1f, 1f)
        outR = ((rumbleR.lowpass * 1.2 + sizzleR.highpass * 0.3) * swell).toFloat().coerceIn(-1f, 1f)
    }
}
