package com.example.ads

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AdsState(
    val initialized: Boolean = false,
    val enabled: Boolean = true,
    val bannerHtml: String = AdConfig.DEFAULT_BANNER_HTML
) {
    /** True when the slot should be composed: ads on and a tag configured. */
    val bannerReady: Boolean get() = enabled && bannerHtml.isNotBlank()
}

/**
 * Prefs-backed holder for the Steria ad config. No SDK, no network calls of its own —
 * the WebView slot renders whatever tag string is stored here.
 */
object AdsManager {
    private const val PREFS_NAME = "steria_ads_prefs"
    private const val KEY_ENABLED = "ads_enabled"
    private const val KEY_BANNER_HTML = "banner_html"

    private val _state = MutableStateFlow(AdsState())
    val state: StateFlow<AdsState> = _state.asStateFlow()

    fun initialize(context: Context) {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _state.value = AdsState(
            initialized = true,
            enabled = prefs.getBoolean(KEY_ENABLED, true),
            bannerHtml = prefs.getString(KEY_BANNER_HTML, null) ?: AdConfig.DEFAULT_BANNER_HTML
        )
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        _state.value = _state.value.copy(enabled = enabled)
    }

    fun setBannerHtml(context: Context, html: String) {
        val clean = html.trim()
        prefs(context).edit().putString(KEY_BANNER_HTML, clean).apply()
        _state.value = _state.value.copy(bannerHtml = clean)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
