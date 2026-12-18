package com.example.ads

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AdsState(
    val initialized: Boolean = false,
    val enabled: Boolean = true,
    val zoneInputs: Map<AdConfig.AdPlacement, String> = emptyMap()
) {
    /** Raw input for a zone: operator override when present, otherwise the built-in key. */
    fun inputFor(placement: AdConfig.AdPlacement): String =
        zoneInputs[placement]?.takeIf { it.isNotBlank() } ?: placement.defaultInput

    /** Zone key parsed out of the current input ("" when nothing usable). */
    fun keyFor(placement: AdConfig.AdPlacement): String = Adsterra.extractKey(inputFor(placement))

    /** Final HTML handed to the WebView slot ("" when ads are off or the input is unusable). */
    fun htmlFor(placement: AdConfig.AdPlacement): String =
        if (enabled) {
            Adsterra.renderHtml(inputFor(placement), placement.width, placement.height)
        } else {
            ""
        }

    fun readyFor(placement: AdConfig.AdPlacement): Boolean = htmlFor(placement).isNotBlank()

    val readyPlacements: List<AdConfig.AdPlacement>
        get() = AdConfig.AdPlacement.entries.filter { readyFor(it) }

    val anyReady: Boolean get() = readyPlacements.isNotEmpty()
}

/**
 * Prefs-backed holder for the five Adsterra zones. No SDK — each WebView slot renders its tag.
 */
object AdsManager {
    private const val PREFS_NAME = "adsterra_ads_prefs"
    private const val KEY_ENABLED = "ads_enabled"
    private const val KEY_ZONE_PREFIX = "zone_"
    private const val LEGACY_BANNER_INPUT = "banner_input"

    private val _state = MutableStateFlow(AdsState())
    val state: StateFlow<AdsState> = _state.asStateFlow()

    fun initialize(context: Context) {
        val prefs = prefs(context)
        val legacy = prefs.getString(LEGACY_BANNER_INPUT, null)
        val zones = AdConfig.AdPlacement.entries.associateWith { placement ->
            prefs.getString(KEY_ZONE_PREFIX + placement.slotId, null)
                ?: if (placement == AdConfig.AdPlacement.HOME_DOCK && !legacy.isNullOrBlank()) {
                    legacy
                } else {
                    placement.defaultInput
                }
        }
        _state.value = AdsState(
            initialized = true,
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            zoneInputs = zones
        )
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        _state.value = _state.value.copy(enabled = enabled)
    }

    /** Store a per-zone override. Blank input restores the built-in operator key. */
    fun setZoneInput(context: Context, placement: AdConfig.AdPlacement, input: String) {
        val clean = input.trim().ifBlank { placement.defaultInput }
        prefs(context).edit().putString(KEY_ZONE_PREFIX + placement.slotId, clean).apply()
        _state.value = _state.value.copy(
            zoneInputs = _state.value.zoneInputs + (placement to clean)
        )
    }

    fun resetZoneInput(context: Context, placement: AdConfig.AdPlacement) {
        prefs(context).edit().remove(KEY_ZONE_PREFIX + placement.slotId).apply()
        _state.value = _state.value.copy(
            zoneInputs = _state.value.zoneInputs + (placement to placement.defaultInput)
        )
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
