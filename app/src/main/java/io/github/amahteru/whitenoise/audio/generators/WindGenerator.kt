package io.github.amahteru.whitenoise.audio.generators

import kotlin.math.PI
import kotlin.math.abs

internal class WindGenerator(sampleRate: Double) : NoiseGenerator() {
    private val piOverSampleRate = PI / sampleRate
    private val gust = OnePoleLowpass(1.0 - 2.0 * PI * 0.15 / sampleRate)
    private val left = StateVariableFilter(1.414)
    private val right = StateVariableFilter(1.414)

    override fun reset() {
        gust.reset()
        left.reset()
        right.reset()
    }

    override fun process(whiteL: Float, whiteR: Float) {
        val amplified = gust.process(whiteL.toDouble()) * 80.0
        val gust01 = amplified / (1.0 + abs(amplified)) * 0.5 + 0.5
        val cutoff = 80.0 + gust01 * gust01 * 170.0
        val coefficient = 2.0 * cutoff * piOverSampleRate
        left.process(whiteL.toDouble(), coefficient)
        right.process(whiteR.toDouble(), coefficient)
        outL = (left.lowpass * 4.07).toFloat()
        outR = (right.lowpass * 4.07).toFloat()
    }
}
