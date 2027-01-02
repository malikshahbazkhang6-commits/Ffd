package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.LucidThemeId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.audioFlowDataStore by preferencesDataStore(name = "audio_flow_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val REFRESH_INTERVAL = stringPreferencesKey("refresh_interval")
        val PATH_LOSS_ENV = stringPreferencesKey("path_loss_env")
        val TX_POWER_REF = intPreferencesKey("tx_power_ref")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val BATTERY_ALERTS = booleanPreferencesKey("battery_alerts")
        val LOW_BATTERY_THRESHOLD = intPreferencesKey("low_battery_threshold")
        val CONNECTION_ALERTS = booleanPreferencesKey("connection_alerts")
        val LEFT_BALANCE = floatPreferencesKey("left_balance")
        val RIGHT_BALANCE = floatPreferencesKey("right_balance")
        val LINKED_BALANCE = booleanPreferencesKey("linked_balance")
        val STEREO_REVERSE_ENABLED = booleanPreferencesKey("stereo_reverse_enabled")
    }

    val preferencesFlow: Flow<AudioFlowPreferences> = context.audioFlowDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs -> prefs.toModel() }

    private fun Preferences.toModel(): AudioFlowPreferences {
        val theme = runCatching {
            LucidThemeId.valueOf(this[Keys.THEME_ID] ?: LucidThemeId.LIQUID_CYAN.name)
        }.getOrDefault(LucidThemeId.LIQUID_CYAN)

        val refresh = runCatching {
            RefreshInterval.valueOf(this[Keys.REFRESH_INTERVAL] ?: RefreshInterval.SEC_5.name)
        }.getOrDefault(RefreshInterval.SEC_5)

        val env = runCatching {
            PathLossEnv.valueOf(this[Keys.PATH_LOSS_ENV] ?: PathLossEnv.INDOOR.name)
        }.getOrDefault(PathLossEnv.INDOOR)

        return AudioFlowPreferences(
            themeId = theme,
            refreshInterval = refresh,
            pathLossEnv = env,
            txPowerRefDbm = (this[Keys.TX_POWER_REF] ?: -59).coerceIn(-80, -40),
            hapticsEnabled = this[Keys.HAPTICS_ENABLED] ?: true,
            batteryAlertsEnabled = this[Keys.BATTERY_ALERTS] ?: true,
            lowBatteryThreshold = (this[Keys.LOW_BATTERY_THRESHOLD] ?: 20).coerceIn(5, 50),
            connectionAlertsEnabled = this[Keys.CONNECTION_ALERTS] ?: true,
            leftBalance = (this[Keys.LEFT_BALANCE] ?: 0.85f).coerceIn(0f, 1f),
            rightBalance = (this[Keys.RIGHT_BALANCE] ?: 0.85f).coerceIn(0f, 1f),
            linkedBalance = this[Keys.LINKED_BALANCE] ?: false,
            stereoReverseEnabled = this[Keys.STEREO_REVERSE_ENABLED] ?: false,
        )
    }

    suspend fun setTheme(id: LucidThemeId) {
        context.audioFlowDataStore.edit { it[Keys.THEME_ID] = id.name }
    }

    suspend fun setRefreshInterval(interval: RefreshInterval) {
        context.audioFlowDataStore.edit { it[Keys.REFRESH_INTERVAL] = interval.name }
    }

    suspend fun setPathLossEnv(env: PathLossEnv) {
        context.audioFlowDataStore.edit { it[Keys.PATH_LOSS_ENV] = env.name }
    }

    suspend fun setTxPowerRef(txPowerDbm: Int) {
        context.audioFlowDataStore.edit { it[Keys.TX_POWER_REF] = txPowerDbm.coerceIn(-80, -40) }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.audioFlowDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setBatteryAlertsEnabled(enabled: Boolean) {
        context.audioFlowDataStore.edit { it[Keys.BATTERY_ALERTS] = enabled }
    }

    suspend fun setLowBatteryThreshold(threshold: Int) {
        context.audioFlowDataStore.edit { it[Keys.LOW_BATTERY_THRESHOLD] = threshold.coerceIn(5, 50) }
    }

    suspend fun setConnectionAlertsEnabled(enabled: Boolean) {
        context.audioFlowDataStore.edit { it[Keys.CONNECTION_ALERTS] = enabled }
    }

    suspend fun setBalance(left: Float, right: Float) {
        context.audioFlowDataStore.edit {
            it[Keys.LEFT_BALANCE] = left.coerceIn(0f, 1f)
            it[Keys.RIGHT_BALANCE] = right.coerceIn(0f, 1f)
        }
    }

    suspend fun setLinkedBalance(linked: Boolean) {
        context.audioFlowDataStore.edit { it[Keys.LINKED_BALANCE] = linked }
    }

    suspend fun setStereoReverseEnabled(enabled: Boolean) {
        context.audioFlowDataStore.edit { it[Keys.STEREO_REVERSE_ENABLED] = enabled }
    }

    suspend fun resetAll() {
        context.audioFlowDataStore.edit { it.clear() }
    }
}
