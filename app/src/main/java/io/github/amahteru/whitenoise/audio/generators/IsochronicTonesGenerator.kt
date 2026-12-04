package io.github.amahteru.whitenoise.audio.generators

internal class IsochronicTonesGenerator(sampleRate: Double) : NoiseGenerator() {
    private val pulse = Phasor(4.0, sampleRate)
    private val carrier = SineOscillator(200.0, sampleRate)

    override fun reset() {
        pulse.reset()
        carrier.reset()
    }

    override fun process(whiteL: Float, whiteR: Float) {
        val envelope = smoothWave(pulse.next())
        outL = (carrier.next() * 0.326 * envelope).toFloat()
        outR = outL
    }
}
