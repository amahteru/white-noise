package io.github.amahteru.whitenoise.audio.generators

import kotlin.math.PI
import kotlin.math.sin

internal class HeartbeatGenerator(private val sampleRate: Double) : NoiseGenerator() {
    private val beat = Phasor(1.0, sampleRate)
    private val tone = Phasor()

    override fun reset() {
        beat.reset()
        tone.reset()
    }

    private fun pulse(x: Double) = 4.0 * x * (1.0 - x)

    override fun process(whiteL: Float, whiteR: Float) {
        val phase = beat.next()
        var envelope = 0.0
        var hz = 50.0
        if (phase < 0.15) {
            val p = phase / 0.15
            envelope = pulse(p)
            hz = 60.0 - p * 20.0
        } else if (phase > 0.3 && phase < 0.4) {
            val p = (phase - 0.3) / 0.1
            envelope = pulse(p) * 0.8
            hz = 55.0 - p * 15.0
        }
        outL = (sin(2.0 * PI * tone.next(hz / sampleRate)) * envelope * 0.85).toFloat()
        outR = outL
    }
}
