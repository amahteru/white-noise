package io.github.amahteru.whitenoise.audio.generators

import kotlin.math.PI
import kotlin.math.sin

internal class Phasor(hz: Double = 0.0, sampleRate: Double = 1.0) {
    private val increment = hz / sampleRate

    var phase = 0.0
        private set

    fun next(increment: Double = this.increment): Double {
        phase += increment
        if (phase >= 1.0) phase -= 1.0
        return phase
    }

    fun reset() {
        phase = 0.0
    }
}

internal class SineOscillator(hz: Double, sampleRate: Double) {
    private val phasor = Phasor(hz, sampleRate)

    fun next(): Double = sin(2.0 * PI * phasor.next())

    fun reset() = phasor.reset()
}

internal fun smoothWave(phase: Double): Double {
    val tri = if (phase < 0.5) phase * 2.0 else 2.0 - phase * 2.0
    return tri * tri * (3.0 - 2.0 * tri)
}
