package io.github.amahteru.whitenoise.audio.generators

import io.github.amahteru.whitenoise.audio.FastRandom

internal class OceanWavesGenerator(private val sampleRate: Double) : NoiseGenerator() {
    private val pink = pinkNoise()
    private val wave = Phasor()
    private val random = FastRandom()
    private var increment = 0.0
    private var attack = 0.4
    private var amplitude = 1.0

    init {
        nextWave()
    }

    private fun nextWave() {
        increment = 1.0 / ((4.0 + random.nextUnit() * 4.0) * sampleRate)
        attack = 0.3 + random.nextUnit() * 0.2
        amplitude = 0.7 + random.nextUnit() * 0.3
    }

    override fun reset() {
        pink.reset()
        wave.reset()
        nextWave()
    }

    private fun envelope(phase: Double): Double {
        val x = if (phase < attack) phase / attack else 1.0 - (phase - attack) / (1.0 - attack)
        return x * x * (3.0 - 2.0 * x)
    }

    override fun process(whiteL: Float, whiteR: Float) {
        pink.process(whiteL, whiteR)
        val previous = wave.phase
        val phase = wave.next(increment)
        if (phase < previous) nextWave()
        val gain = ((envelope(phase) * 0.9 + 0.1) * amplitude * 1.78).toFloat()
        outL = pink.outL * gain
        outR = pink.outR * gain
    }
}
