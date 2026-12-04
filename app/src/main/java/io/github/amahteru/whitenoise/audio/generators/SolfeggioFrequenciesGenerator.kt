package io.github.amahteru.whitenoise.audio.generators

internal class SolfeggioFrequenciesGenerator(sampleRate: Double) : NoiseGenerator() {
    private val tone = SineOscillator(528.0, sampleRate)

    override fun reset() = tone.reset()

    override fun process(whiteL: Float, whiteR: Float) {
        outL = (tone.next() * 0.191).toFloat()
        outR = outL
    }
}
