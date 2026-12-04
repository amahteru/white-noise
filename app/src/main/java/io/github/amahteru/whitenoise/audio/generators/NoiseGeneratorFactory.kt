package io.github.amahteru.whitenoise.audio.generators

import io.github.amahteru.whitenoise.domain.NoiseType

internal fun pinkNoise() = FilteredNoiseGenerator(0.11) { PinkFilter() }

internal fun deepBrownNoise() = FilteredNoiseGenerator(5.0, ::deepBrownLowpass)

internal object NoiseGeneratorFactory {
    fun create(type: NoiseType, sampleRate: Double): NoiseGenerator =
        when (type) {
            NoiseType.WHITE -> FilteredNoiseGenerator(0.3) { Passthrough }
            NoiseType.PINK -> pinkNoise()
            NoiseType.BROWN -> FilteredNoiseGenerator(3.5, ::brownLowpass)
            NoiseType.DEEP_BROWN -> deepBrownNoise()
            NoiseType.BLUE -> FilteredNoiseGenerator(0.17) { PinkFilter() then Differentiator() }
            NoiseType.VIOLET -> FilteredNoiseGenerator(0.22) { Differentiator() }
            NoiseType.GREY ->
                FilteredNoiseGenerator(0.14) {
                    Biquad.lowShelf(250.0, 15.0, sampleRate) then
                        Biquad.highShelf(8000.0, 8.0, sampleRate)
                }
            NoiseType.GREEN ->
                FilteredNoiseGenerator(1.24) { Biquad.bandpass(500.0, 0.5, sampleRate) }
            NoiseType.BLACK ->
                FilteredNoiseGenerator(5.5) { brownLowpass() then deepBrownLowpass() }
            NoiseType.VELVET -> FilteredNoiseGenerator(5.5) { VelvetFilter(sampleRate) }
            NoiseType.OCEAN_WAVES -> OceanWavesGenerator(sampleRate)
            NoiseType.BINAURAL_BEATS -> BinauralBeatsGenerator(sampleRate)
            NoiseType.WIND -> WindGenerator(sampleRate)
            NoiseType.AIRPLANE_CABIN -> AirplaneCabinGenerator(sampleRate)
            NoiseType.HEARTBEAT -> HeartbeatGenerator(sampleRate)
            NoiseType.ISOCHRONIC_TONES -> IsochronicTonesGenerator(sampleRate)
            NoiseType.SOLFEGGIO_FREQUENCIES -> SolfeggioFrequenciesGenerator(sampleRate)
            NoiseType.WOMB_SOUNDS -> WombSoundsGenerator(sampleRate)
            NoiseType.RAIN -> RainGenerator(sampleRate)
            NoiseType.CAMPFIRE -> CampfireGenerator(sampleRate)
        }
}
