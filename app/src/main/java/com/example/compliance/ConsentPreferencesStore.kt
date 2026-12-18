package com.example.compliance

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TrackingConsentState(
    val hasRespondedBanner: Boolean = false,
    val essentialOnlyActive: Boolean = true,
    val analyticsEnabled: Boolean = false,
    val sessionReplayDiagnosticsEnabled: Boolean = false,
    val lastUpdatedEpochMs: Long = 0L
)

/**
 * Stores explicit DPDP tracking & session-diagnostics consent preferences.
 * Strictly defaults optional analytics and session replay/diagnostics to OFF (false)
 * until the user gives explicit affirmative consent, and supports 1-tap withdrawal anytime.
 */
class ConsentPreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("kisan_mitra_consent_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<TrackingConsentState> = _state.asStateFlow()

    private fun readState(): TrackingConsentState {
        return TrackingConsentState(
            hasRespondedBanner = prefs.getBoolean(KEY_RESPONDED, false),
            essentialOnlyActive = true,
            analyticsEnabled = prefs.getBoolean(KEY_ANALYTICS, false),
            sessionReplayDiagnosticsEnabled = prefs.getBoolean(KEY_SESSION_REPLAY, false),
            lastUpdatedEpochMs = prefs.getLong(KEY_UPDATED_AT, 0L)
        )
    }

    fun acceptSelected(analytics: Boolean, sessionReplayDiagnostics: Boolean) {
        val now = System.currentTimeMillis()
        prefs.edit()
            .putBoolean(KEY_RESPONDED, true)
            .putBoolean(KEY_ANALYTICS, analytics)
            .putBoolean(KEY_SESSION_REPLAY, sessionReplayDiagnostics)
            .putLong(KEY_UPDATED_AT, now)
            .apply()
        _state.value = readState()
    }

    fun setEssentialOnly() {
        acceptSelected(analytics = false, sessionReplayDiagnostics = false)
    }

    fun acceptAllOptional() {
        // Even on "Accept All", session diagnostics remain masked and user-revocable anytime
        acceptSelected(analytics = true, sessionReplayDiagnostics = true)
    }

    fun withdrawAllConsent() {
        val now = System.currentTimeMillis()
        prefs.edit()
            .putBoolean(KEY_RESPONDED, true)
            .putBoolean(KEY_ANALYTICS, false)
            .putBoolean(KEY_SESSION_REPLAY, false)
            .putLong(KEY_UPDATED_AT, now)
            .apply()
        _state.value = readState()
    }

    fun resetForAccountDeletion() {
        prefs.edit().clear().apply()
        _state.value = TrackingConsentState()
    }

    companion object {
        private const val KEY_RESPONDED = "banner_responded"
        private const val KEY_ANALYTICS = "analytics_consent_opt_in"
        private const val KEY_SESSION_REPLAY = "session_replay_diagnostics_opt_in"
        private const val KEY_UPDATED_AT = "consent_updated_epoch_ms"
    }
}
