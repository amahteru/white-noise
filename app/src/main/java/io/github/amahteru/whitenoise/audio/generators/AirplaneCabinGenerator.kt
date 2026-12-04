package io.github.amahteru.whitenoise.audio.generators

internal class AirplaneCabinGenerator(sampleRate: Double) : NoiseGenerator() {
    private val rumble = FilteredNoiseGenerator(4.0, ::deepBrownLowpass)
    private val drone = SineOscillator(160.0, sampleRate)

    override fun reset() {
        rumble.reset()
        drone.reset()
    }

    override fun process(whiteL: Float, whiteR: Float) {
        rumble.process(whiteL, whiteR)
        val droneLevel = (drone.next() * 0.2).toFloat()
        outL = rumble.outL + droneLevel
        outR = rumble.outR + droneLevel
    }
}
