package io.github.amahteru.whitenoise.audio

internal class FastRandom(seed: Long = System.nanoTime()) {
    private var state = if (seed == 0L) 1L else seed

    private fun next24Bits(): Float {
        state = state xor (state shl 13)
        state = state xor (state ushr 7)
        state = state xor (state shl 17)
        return (state ushr 40).toFloat()
    }

    fun nextUnit(): Float = next24Bits() * 5.9604645E-8f

    fun nextBipolar(): Float = next24Bits() * 1.1920929E-7f - 1f
}
