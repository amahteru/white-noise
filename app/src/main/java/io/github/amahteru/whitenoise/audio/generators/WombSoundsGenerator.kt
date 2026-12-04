package io.github.amahteru.whitenoise.audio.generators

internal class WombSoundsGenerator(sampleRate: Double) : NoiseGenerator() {
    private val heartbeat = HeartbeatGenerator(sampleRate)
    private val fluid = deepBrownNoise()
    private val breath = Phasor(0.3, sampleRate)

    override fun reset() {
        heartbeat.reset()
        fluid.reset()
        breath.reset()
    }

    override fun process(whiteL: Float, whiteR: Float) {
        heartbeat.process(whiteL, whiteR)
        fluid.process(whiteL, whiteR)
        val fluidGain = 0.703f * (0.6 + 0.4 * smoothWave(breath.next())).toFloat()
        outL = heartbeat.outL * 0.793f + fluid.outL * fluidGain
        outR = heartbeat.outR * 0.793f + fluid.outR * fluidGain
    }
}
