package io.github.amahteru.whitenoise.audio.generators

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

internal interface MonoFilter {
    fun process(x: Double): Double

    fun reset()

    infix fun then(next: MonoFilter): MonoFilter = Chain(this, next)
}

private class Chain(private val first: MonoFilter, private val second: MonoFilter) : MonoFilter {
    override fun process(x: Double) = second.process(first.process(x))

    override fun reset() {
        first.reset()
        second.reset()
    }
}

internal object Passthrough : MonoFilter {
    override fun process(x: Double) = x

    override fun reset() {}
}

internal class OnePoleLowpass(private val pole: Double, private val gain: Double = 1.0 - pole) :
    MonoFilter {
    private var state = 0.0

    override fun process(x: Double): Double {
        state = state * pole + x * gain
        return state
    }

    override fun reset() {
        state = 0.0
    }
}

internal fun brownLowpass() = OnePoleLowpass(0.98039, 0.01961)

internal fun deepBrownLowpass() = OnePoleLowpass(0.9901, 0.0099)

internal class Differentiator : MonoFilter {
    private var last = 0.0

    override fun process(x: Double): Double {
        val y = x - last
        last = x
        return y
    }

    override fun reset() {
        last = 0.0
    }
}

internal class PinkFilter : MonoFilter {
    private var b0 = 0.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var b3 = 0.0
    private var b4 = 0.0
    private var b5 = 0.0
    private var b6 = 0.0

    override fun process(x: Double): Double {
        b0 = 0.99886 * b0 + x * 0.0555179
        b1 = 0.99332 * b1 + x * 0.0750759
        b2 = 0.96900 * b2 + x * 0.1538520
        b3 = 0.86650 * b3 + x * 0.3104856
        b4 = 0.55000 * b4 + x * 0.5329522
        b5 = -0.7616 * b5 - x * 0.0168980
        val pink = b0 + b1 + b2 + b3 + b4 + b5 + b6 + x * 0.5362
        b6 = x * 0.115926
        return pink
    }

    override fun reset() {
        b0 = 0.0
        b1 = 0.0
        b2 = 0.0
        b3 = 0.0
        b4 = 0.0
        b5 = 0.0
        b6 = 0.0
    }
}

internal class Biquad
private constructor(
    private val b0: Double,
    private val b1: Double,
    private val b2: Double,
    private val a1: Double,
    private val a2: Double,
) : MonoFilter {
    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    override fun process(x: Double): Double {
        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1
        x1 = x
        y2 = y1
        y1 = y
        return y
    }

    override fun reset() {
        x1 = 0.0
        x2 = 0.0
        y1 = 0.0
        y2 = 0.0
    }

    companion object {
        private fun normalized(
            b0: Double,
            b1: Double,
            b2: Double,
            a0: Double,
            a1: Double,
            a2: Double,
        ) = Biquad(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)

        fun bandpass(hz: Double, q: Double, sampleRate: Double): Biquad {
            val w0 = 2.0 * PI * hz / sampleRate
            val alpha = sin(w0) / (2.0 * q)
            return normalized(alpha, 0.0, -alpha, 1.0 + alpha, -2.0 * cos(w0), 1.0 - alpha)
        }

        fun lowShelf(hz: Double, gainDb: Double, sampleRate: Double): Biquad {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * hz / sampleRate
            val cosW0 = cos(w0)
            val k = 2.0 * sqrt(a) * sin(w0) / sqrt(2.0)
            return normalized(
                a * ((a + 1) - (a - 1) * cosW0 + k),
                2.0 * a * ((a - 1) - (a + 1) * cosW0),
                a * ((a + 1) - (a - 1) * cosW0 - k),
                (a + 1) + (a - 1) * cosW0 + k,
                -2.0 * ((a - 1) + (a + 1) * cosW0),
                (a + 1) + (a - 1) * cosW0 - k,
            )
        }

        fun highShelf(hz: Double, gainDb: Double, sampleRate: Double): Biquad {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * hz / sampleRate
            val cosW0 = cos(w0)
            val k = 2.0 * sqrt(a) * sin(w0) / sqrt(2.0)
            return normalized(
                a * ((a + 1) + (a - 1) * cosW0 + k),
                -2.0 * a * ((a - 1) + (a + 1) * cosW0),
                a * ((a + 1) + (a - 1) * cosW0 - k),
                (a + 1) - (a - 1) * cosW0 + k,
                2.0 * ((a - 1) - (a + 1) * cosW0),
                (a + 1) - (a - 1) * cosW0 - k,
            )
        }
    }
}

internal class StateVariableFilter(private val damping: Double) {
    var lowpass = 0.0
        private set

    var highpass = 0.0
        private set

    private var bandpass = 0.0

    fun process(x: Double, coefficient: Double) {
        highpass = x - lowpass - damping * bandpass
        bandpass += coefficient * highpass
        lowpass += coefficient * bandpass
    }

    fun reset() {
        lowpass = 0.0
        highpass = 0.0
        bandpass = 0.0
    }
}

internal class VelvetFilter(sampleRate: Double) : MonoFilter {
    private val baseGrid = (0.00034 * sampleRate).toInt().coerceAtLeast(1)
    private val gridVariance = 0.00034 * sampleRate
    private val smoother = OnePoleLowpass(0.95238, 0.04762)
    private var counter = 0
    private var grid = 22

    override fun process(x: Double): Double {
        counter++
        val pulse =
            if (counter >= grid) {
                counter = 0
                grid = baseGrid + ((x + 1.0) * 0.5 * gridVariance).toInt()
                if (x > 0) 1.0 else -1.0
            } else {
                0.0
            }
        return smoother.process(pulse)
    }

    override fun reset() {
        counter = 0
        smoother.reset()
    }
}
