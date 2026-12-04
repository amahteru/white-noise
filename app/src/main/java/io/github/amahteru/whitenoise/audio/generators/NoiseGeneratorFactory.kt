package io.github.amahteru.whitenoise.audio.generators

import io.github.amahteru.whitenoise.domain.NoiseType

internal fun pinkNoise() = FilteredNoiseGenerator(0.0744) { PinkFilter() }

internal fun deepBrownNoise() = FilteredNoiseGenerator(4.27, ::deepBrownLowpass)

internal object NoiseGeneratorFactory {
    fun create(type: NoiseType, sampleRate: Double): NoiseGenerator =
        when (type) {
            NoiseType.WHITE -> FilteredNoiseGenerator(0.152) { Passthrough }
            NoiseType.PINK -> pinkNoise()
            NoiseType.BROWN -> FilteredNoiseGenerator(2.61, ::brownLowpass)
            NoiseType.DEEP_BROWN -> deepBrownNoise()
            NoiseType.BLUE -> FilteredNoiseGenerator(0.0819) { PinkFilter() then Differentiator() }
            NoiseType.VIOLET -> FilteredNoiseGenerator(0.105) { Differentiator() }
            NoiseType.GREY ->
                FilteredNoiseGenerator(0.0727) {
                    Biquad.lowShelf(250.0, 15.0, sampleRate) then
                        Biquad.highShelf(8000.0, 8.0, sampleRate)
                }
            NoiseType.GREEN ->
                FilteredNoiseGenerator(0.774) { Biquad.bandpass(500.0, 0.5, sampleRate) }
            NoiseType.BLACK ->
                FilteredNoiseGenerator(6.5) { brownLowpass() then deepBrownLowpass() }
            NoiseType.VELVET -> FilteredNoiseGenerator(4.04) { VelvetFilter(sampleRate) }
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
