package io.github.amahteru.whitenoise.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.amahteru.whitenoise.domain.DailyStopSchedule
import io.github.amahteru.whitenoise.domain.NoiseType
import io.github.amahteru.whitenoise.domain.Settings
import io.github.amahteru.whitenoise.domain.ThemeMode
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class PersistedTimer(val endTime: Long, val remaining: Long, val total: Long)

@Singleton
class SettingsDataStore @Inject constructor(@ApplicationContext context: Context) {
    private val dataStore = context.dataStore

    val settings: Flow<Settings> = dataStore.data.map { it.toSettings() }.distinctUntilChanged()

    suspend fun saveVolume(volume: Float) = save(VOLUME, volume)

    suspend fun saveBalance(balance: Float) = save(BALANCE, balance)

    suspend fun saveNoiseType(noiseType: NoiseType) = save(NOISE_TYPE, noiseType.name)

    suspend fun saveSleepTimer(minutes: Int) = save(SLEEP_TIMER, minutes)

    suspend fun saveThemeMode(mode: ThemeMode) = save(THEME_MODE, mode.name)

    suspend fun saveSpatialAudio(enabled: Boolean) = save(SPATIAL_AUDIO, enabled)

    suspend fun saveDailyStop(schedule: DailyStopSchedule) {
        dataStore.edit {
            it[DAILY_STOP_ENABLED] = schedule.enabled
            it[DAILY_STOP_MINUTE] = schedule.minuteOfDay
            it[DAILY_STOP_DAYS] = schedule.days.fold(0) { mask, day -> mask or (1 shl day.ordinal) }
        }
    }

    suspend fun readTimer(): PersistedTimer =
        dataStore.data.first().let {
            PersistedTimer(
                endTime = it[TIMER_END_TIME] ?: 0L,
                remaining = it[TIMER_REMAINING] ?: 0L,
                total = it[TOTAL_TIMER_MILLIS] ?: 0L,
            )
        }

    suspend fun saveTimer(endTime: Long, remaining: Long, total: Long? = null) {
        dataStore.edit {
            it[TIMER_END_TIME] = endTime
            it[TIMER_REMAINING] = remaining
            if (total != null) it[TOTAL_TIMER_MILLIS] = total
        }
    }

    private suspend fun <T> save(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private fun Preferences.toSettings(): Settings {
        val default = Settings()
        val defaultStop = default.dailyStop
        return Settings(
            volume = this[VOLUME] ?: default.volume,
            balance = this[BALANCE] ?: default.balance,
            noiseType = this[NOISE_TYPE].toEnumOrNull<NoiseType>() ?: default.noiseType,
            sleepTimerMinutes = this[SLEEP_TIMER] ?: default.sleepTimerMinutes,
            themeMode = this[THEME_MODE].toEnumOrNull<ThemeMode>() ?: default.themeMode,
            isSpatialAudioEnabled = this[SPATIAL_AUDIO] ?: default.isSpatialAudioEnabled,
            dailyStop =
                DailyStopSchedule(
                    enabled = this[DAILY_STOP_ENABLED] ?: defaultStop.enabled,
                    minuteOfDay = this[DAILY_STOP_MINUTE] ?: defaultStop.minuteOfDay,
                    days =
                        this[DAILY_STOP_DAYS]?.let { mask ->
                            DayOfWeek.entries.filter { mask and (1 shl it.ordinal) != 0 }.toSet()
                        } ?: defaultStop.days,
                ),
        )
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrNull(): T? =
        enumValues<T>().firstOrNull { it.name.equals(this, ignoreCase = true) }

    private companion object {
        val VOLUME = floatPreferencesKey("volume")
        val BALANCE = floatPreferencesKey("balance")
        val NOISE_TYPE = stringPreferencesKey("noise_type")
        val SLEEP_TIMER = intPreferencesKey("sleep_timer")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SPATIAL_AUDIO = booleanPreferencesKey("spatial_audio")
        val DAILY_STOP_ENABLED = booleanPreferencesKey("daily_stop_enabled")
        val DAILY_STOP_MINUTE = intPreferencesKey("daily_stop_minute")
        val DAILY_STOP_DAYS = intPreferencesKey("daily_stop_days")
        val TIMER_END_TIME = longPreferencesKey("timer_end_time")
        val TIMER_REMAINING = longPreferencesKey("timer_remaining")
        val TOTAL_TIMER_MILLIS = longPreferencesKey("total_timer_millis")
    }
}
