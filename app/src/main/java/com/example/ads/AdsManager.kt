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

    /** True when the operator has stored a valid override for this zone. */
    fun isOverridden(placement: AdConfig.AdPlacement): Boolean = zoneInputs.containsKey(placement)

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
 * Prefs-backed holder for the five Adsterra zones. All five built-in zones are active by
 * default — no SDK and no user setup. Settings overrides are optional and validated on load:
 * a blank, legacy, or unparsable stored value is ignored so the built-in key always renders.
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
        if (prefs.contains(LEGACY_BANNER_INPUT)) {
            prefs.edit().remove(LEGACY_BANNER_INPUT).apply()
        }
        val overrides = buildMap {
            AdConfig.AdPlacement.entries.forEach { placement ->
                val stored = prefs.getString(KEY_ZONE_PREFIX + placement.slotId, null)?.trim()
                if (!stored.isNullOrEmpty() &&
                    stored != placement.defaultInput &&
                    Adsterra.extractKey(stored).isNotEmpty()
                ) {
                    put(placement, stored)
                }
            }
        }
        _state.value = AdsState(
            initialized = true,
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            zoneInputs = overrides
        )
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        _state.value = _state.value.copy(enabled = enabled)
    }

    /**
     * Store a per-zone override. Blank, built-in, or unparsable input clears the override so
     * the built-in operator zone stays active.
     */
    fun setZoneInput(context: Context, placement: AdConfig.AdPlacement, input: String) {
        val clean = input.trim()
        val valid = clean.isNotEmpty() &&
            clean != placement.defaultInput &&
            Adsterra.extractKey(clean).isNotEmpty()
        val editor = prefs(context).edit().remove(LEGACY_BANNER_INPUT)
        val current = _state.value
        if (valid) {
            editor.putString(KEY_ZONE_PREFIX + placement.slotId, clean).apply()
            _state.value = current.copy(zoneInputs = current.zoneInputs + (placement to clean))
        } else {
            editor.remove(KEY_ZONE_PREFIX + placement.slotId).apply()
            _state.value = current.copy(zoneInputs = current.zoneInputs - placement)
        }
    }

    fun resetZoneInput(context: Context, placement: AdConfig.AdPlacement) {
        prefs(context).edit()
            .remove(KEY_ZONE_PREFIX + placement.slotId)
            .remove(LEGACY_BANNER_INPUT)
            .apply()
        val current = _state.value
        _state.value = current.copy(zoneInputs = current.zoneInputs - placement)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
