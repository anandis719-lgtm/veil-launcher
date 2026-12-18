package com.example.ads

/**
 * Steria ad inventory — the one place the provider's tags live in the build.
 *
 * Steria serves creatives as HTML/JS tags (script or iframe snippet per placement).
 * Paste the tag from your Steria dashboard into [DEFAULT_BANNER_HTML] and rebuild,
 * or paste it at runtime in Settings -> Ads (stored in SharedPreferences, no rebuild).
 */
object AdConfig {
    const val PROVIDER_NAME = "Steria"

    /** Banner placement tag. Empty = slot stays hidden until a tag is pasted in Settings. */
    const val DEFAULT_BANNER_HTML = ""

    /** Height of the banner slot in dp. Matches the 320x50 / 300x50 tag size. */
    const val BANNER_HEIGHT_DP = 58
}
