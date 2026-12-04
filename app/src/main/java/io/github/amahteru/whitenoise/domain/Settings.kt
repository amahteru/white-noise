package io.github.amahteru.whitenoise.domain

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class Settings(
    val volume: Float = 0.5f,
    val balance: Float = 0f,
    val noiseType: NoiseType = NoiseType.WHITE,
    val sleepTimerMinutes: Int = 0,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isSpatialAudioEnabled: Boolean = false,
    val dailyStop: DailyStopSchedule = DailyStopSchedule(),
)
