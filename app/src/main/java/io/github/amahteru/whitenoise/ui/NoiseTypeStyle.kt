package io.github.amahteru.whitenoise.ui

import androidx.annotation.DrawableRes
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
    val label: String,
    @DrawableRes val icon: Int,
    val category: NoiseCategory,
    val tint: Color? = null,
)

private fun colorNoise(label: String, tint: Long) =
    NoiseStyle(label, R.drawable.ic_circle, NoiseCategory.COLOR, Color(tint))

private fun otherSound(label: String, @DrawableRes icon: Int) =
    NoiseStyle(label, icon, NoiseCategory.OTHER)

val NoiseType.style: NoiseStyle
    get() =
        when (this) {
            NoiseType.BLACK -> colorNoise("黑噪音", 0xFF4A4F54)
            NoiseType.DEEP_BROWN -> colorNoise("深棕噪音", 0xFF75665E)
            NoiseType.BROWN -> colorNoise("棕噪音", 0xFFA38C7D)
            NoiseType.PINK -> colorNoise("粉噪音", 0xFFC6A4A4)
            NoiseType.WHITE -> colorNoise("白噪音", 0xFFE6E4E1)
            NoiseType.BLUE -> colorNoise("蓝噪音", 0xFF92A8B5)
            NoiseType.VIOLET -> colorNoise("紫噪音", 0xFFA69FAD)
            NoiseType.GREEN -> colorNoise("绿噪音", 0xFF9EAD9B)
            NoiseType.GREY -> colorNoise("灰噪音", 0xFF9E9E9E)
            NoiseType.VELVET -> otherSound("天鹅绒噪音", R.drawable.ic_grain)
            NoiseType.OCEAN_WAVES -> otherSound("海浪声", R.drawable.ic_waves)
            NoiseType.BINAURAL_BEATS -> otherSound("双耳节拍", R.drawable.ic_headphones)
            NoiseType.ISOCHRONIC_TONES -> otherSound("等时音", R.drawable.ic_graphic_eq)
            NoiseType.SOLFEGGIO_FREQUENCIES -> otherSound("冥想频率", R.drawable.ic_spa)
            NoiseType.WOMB_SOUNDS -> otherSound("子宫环境", R.drawable.ic_child_care)
            NoiseType.WIND -> otherSound("风声", R.drawable.ic_air)
            NoiseType.AIRPLANE_CABIN -> otherSound("飞机机舱", R.drawable.ic_flight)
            NoiseType.HEARTBEAT -> otherSound("心跳声", R.drawable.ic_favorite)
            NoiseType.RAIN -> otherSound("雨声", R.drawable.ic_water_drop)
            NoiseType.CAMPFIRE -> otherSound("营火声", R.drawable.ic_local_fire_department)
        }
