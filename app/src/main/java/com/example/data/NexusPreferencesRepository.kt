package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.AiProviderType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexusDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexus_settings")

data class UserSettings(
    val selectedProvider: AiProviderType = AiProviderType.GEMINI,
    val demoModeEnabled: Boolean = true,
    val memoryEnabled: Boolean = true,
    val visionScreenshotsEnabled: Boolean = true,
    val confirmSensitiveActions: Boolean = true,
    val redactSensitiveData: Boolean = true,
    val floatingStopOverlayEnabled: Boolean = false,
    val automationConsentAccepted: Boolean = false,
    val neonGlowIntensity: Float = 0.85f
)

class NexusPreferencesRepository(private val context: Context) {

    private object Keys {
        val SELECTED_PROVIDER = stringPreferencesKey("selected_provider")
        val DEMO_MODE = booleanPreferencesKey("demo_mode_enabled")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val VISION_SCREENSHOTS = booleanPreferencesKey("vision_screenshots_enabled")
        val CONFIRM_SENSITIVE = booleanPreferencesKey("confirm_sensitive_actions")
        val REDACT_SENSITIVE = booleanPreferencesKey("redact_sensitive_data")
        val FLOATING_OVERLAY = booleanPreferencesKey("floating_stop_overlay")
        val AUTOMATION_CONSENT = booleanPreferencesKey("automation_consent_accepted")
        val NEON_GLOW = floatPreferencesKey("neon_glow_intensity")
    }

    val settings: Flow<UserSettings> = context.nexusDataStore.data.map { prefs ->
        val providerName = prefs[Keys.SELECTED_PROVIDER]
        val provider = AiProviderType.entries.firstOrNull { it.name == providerName } ?: AiProviderType.GEMINI
        UserSettings(
            selectedProvider = provider,
            demoModeEnabled = prefs[Keys.DEMO_MODE] ?: true,
            memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
            visionScreenshotsEnabled = prefs[Keys.VISION_SCREENSHOTS] ?: true,
            confirmSensitiveActions = prefs[Keys.CONFIRM_SENSITIVE] ?: true,
            redactSensitiveData = prefs[Keys.REDACT_SENSITIVE] ?: true,
            floatingStopOverlayEnabled = prefs[Keys.FLOATING_OVERLAY] ?: false,
            automationConsentAccepted = prefs[Keys.AUTOMATION_CONSENT] ?: false,
            neonGlowIntensity = prefs[Keys.NEON_GLOW] ?: 0.85f
        )
    }

    suspend fun setSelectedProvider(provider: AiProviderType) {
        context.nexusDataStore.edit { it[Keys.SELECTED_PROVIDER] = provider.name }
    }

    suspend fun setDemoModeEnabled(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.DEMO_MODE] = enabled }
    }

    suspend fun setMemoryEnabled(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.MEMORY_ENABLED] = enabled }
    }

    suspend fun setVisionScreenshotsEnabled(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.VISION_SCREENSHOTS] = enabled }
    }

    suspend fun setConfirmSensitiveActions(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.CONFIRM_SENSITIVE] = enabled }
    }

    suspend fun setRedactSensitiveData(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.REDACT_SENSITIVE] = enabled }
    }

    suspend fun setFloatingStopOverlayEnabled(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.FLOATING_OVERLAY] = enabled }
    }

    suspend fun setAutomationConsentAccepted(accepted: Boolean) {
        context.nexusDataStore.edit { it[Keys.AUTOMATION_CONSENT] = accepted }
    }

    suspend fun setNeonGlowIntensity(intensity: Float) {
        context.nexusDataStore.edit { it[Keys.NEON_GLOW] = intensity.coerceIn(0.2f, 1.0f) }
    }
}
