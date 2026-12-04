package io.github.amahteru.whitenoise.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import io.github.amahteru.whitenoise.R
import io.github.amahteru.whitenoise.domain.NoiseType

enum class NoiseCategory {
    COLOR,
    OTHER;

    val types: List<NoiseType>
        get() = NoiseType.entries.filter { it.style.category == this }
}

data class NoiseStyle(
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    val category: NoiseCategory,
    val tint: Color? = null,
)

private fun colorNoise(@StringRes label: Int, tint: Long) =
    NoiseStyle(label, R.drawable.ic_circle, NoiseCategory.COLOR, Color(tint))

private fun otherSound(@StringRes label: Int, @DrawableRes icon: Int) =
    NoiseStyle(label, icon, NoiseCategory.OTHER)

val NoiseType.style: NoiseStyle
    get() =
        when (this) {
            NoiseType.BLACK -> colorNoise(R.string.noise_black, 0xFF4A4F54)
            NoiseType.DEEP_BROWN -> colorNoise(R.string.noise_deep_brown, 0xFF75665E)
            NoiseType.BROWN -> colorNoise(R.string.noise_brown, 0xFFA38C7D)
            NoiseType.PINK -> colorNoise(R.string.noise_pink, 0xFFC6A4A4)
            NoiseType.WHITE -> colorNoise(R.string.noise_white, 0xFFE6E4E1)
            NoiseType.BLUE -> colorNoise(R.string.noise_blue, 0xFF92A8B5)
            NoiseType.VIOLET -> colorNoise(R.string.noise_violet, 0xFFA69FAD)
            NoiseType.GREEN -> colorNoise(R.string.noise_green, 0xFF9EAD9B)
            NoiseType.GREY -> colorNoise(R.string.noise_grey, 0xFF9E9E9E)
            NoiseType.VELVET -> otherSound(R.string.noise_velvet, R.drawable.ic_grain)
            NoiseType.OCEAN_WAVES -> otherSound(R.string.noise_ocean_waves, R.drawable.ic_waves)
            NoiseType.BINAURAL_BEATS ->
                otherSound(R.string.noise_binaural_beats, R.drawable.ic_headphones)
            NoiseType.ISOCHRONIC_TONES ->
                otherSound(R.string.noise_isochronic_tones, R.drawable.ic_graphic_eq)
            NoiseType.SOLFEGGIO_FREQUENCIES ->
                otherSound(R.string.noise_solfeggio_frequencies, R.drawable.ic_spa)
            NoiseType.WOMB_SOUNDS ->
                otherSound(R.string.noise_womb_sounds, R.drawable.ic_child_care)
            NoiseType.WIND -> otherSound(R.string.noise_wind, R.drawable.ic_air)
            NoiseType.AIRPLANE_CABIN ->
                otherSound(R.string.noise_airplane_cabin, R.drawable.ic_flight)
            NoiseType.HEARTBEAT -> otherSound(R.string.noise_heartbeat, R.drawable.ic_favorite)
            NoiseType.RAIN -> otherSound(R.string.noise_rain, R.drawable.ic_water_drop)
            NoiseType.CAMPFIRE ->
                otherSound(R.string.noise_campfire, R.drawable.ic_local_fire_department)
        }
