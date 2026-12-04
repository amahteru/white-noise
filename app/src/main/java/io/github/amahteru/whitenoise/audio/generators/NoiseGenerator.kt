package io.github.amahteru.whitenoise.audio.generators

internal abstract class NoiseGenerator {
    var outL: Float = 0f
        protected set

    var outR: Float = 0f
        protected set

    abstract fun reset()

    abstract fun process(whiteL: Float, whiteR: Float)
}

internal class FilteredNoiseGenerator(private val gain: Double, newFilter: () -> MonoFilter) :
    NoiseGenerator() {
    private val left = newFilter()
    private val right = newFilter()

    override fun reset() {
        left.reset()
        right.reset()
    }

    override fun process(whiteL: Float, whiteR: Float) {
        outL = (left.process(whiteL.toDouble()) * gain).toFloat()
        outR = (right.process(whiteR.toDouble()) * gain).toFloat()
    }
}
