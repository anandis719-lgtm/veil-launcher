package com.example.ads

/**
 * Adsterra ad inventory — the one place the placement lives in the build.
 * Paste the banner snippet (or just the zone key) into [DEFAULT_BANNER_INPUT] and rebuild,
 * or set it at runtime in Settings -> Ads (stored in SharedPreferences, no rebuild).
 */
object AdConfig {
    const val PROVIDER_NAME = "Adsterra"

    /** Banner snippet or bare zone key. Empty = slot stays hidden until set in Settings. */
    const val DEFAULT_BANNER_INPUT = ""

    /** Standard mobile banner size used when only a bare zone key is supplied. */
    const val BANNER_WIDTH = 320
    const val BANNER_HEIGHT = 50

    /** Slot height in dp for a 50px banner plus padding. */
    const val BANNER_HEIGHT_DP = 58
}
