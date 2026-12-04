package io.github.amahteru.whitenoise.audio.generators

internal class BinauralBeatsGenerator(sampleRate: Double) : NoiseGenerator() {
    private val left = SineOscillator(CARRIER_HZ - BEAT_HZ / 2.0, sampleRate)
    private val right = SineOscillator(CARRIER_HZ + BEAT_HZ / 2.0, sampleRate)

    override fun reset() {
        left.reset()
        right.reset()
    }

    override fun process(whiteL: Float, whiteR: Float) {
        outL = (left.next() * GAIN).toFloat()
        outR = (right.next() * GAIN).toFloat()
    }

    private companion object {
        const val CARRIER_HZ = 200.0
        const val BEAT_HZ = 10.0
        const val GAIN = 0.199
    }
}
