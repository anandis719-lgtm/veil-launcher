package com.example.ads

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AdsState(
    val initialized: Boolean = false,
    val enabled: Boolean = true,
    val bannerInput: String = AdConfig.DEFAULT_BANNER_INPUT
) {
    /** Adsterra zone key parsed out of [bannerInput] ("" when nothing usable is stored). */
    val bannerKey: String get() = Adsterra.extractKey(bannerInput)

    /** Final HTML handed to the WebView slot ("" when ads are off or no input). */
    val bannerHtml: String get() = if (enabled) Adsterra.renderHtml(bannerInput) else ""

    val bannerReady: Boolean get() = bannerHtml.isNotBlank()
}

/**
 * Prefs-backed holder for the Adsterra placement. No SDK — the WebView slot renders the tag.
 */
object AdsManager {
    private const val PREFS_NAME = "adsterra_ads_prefs"
    private const val KEY_ENABLED = "ads_enabled"
    private const val KEY_BANNER_INPUT = "banner_input"

    private val _state = MutableStateFlow(AdsState())
    val state: StateFlow<AdsState> = _state.asStateFlow()

    fun initialize(context: Context) {
        val prefs = prefs(context)
        _state.value = AdsState(
            initialized = true,
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            bannerInput = prefs.getString(KEY_BANNER_INPUT, null) ?: AdConfig.DEFAULT_BANNER_INPUT
        )
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        _state.value = _state.value.copy(enabled = enabled)
    }

    fun setBannerInput(context: Context, input: String) {
        val clean = input.trim()
        prefs(context).edit().putString(KEY_BANNER_INPUT, clean).apply()
        _state.value = _state.value.copy(bannerInput = clean)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
