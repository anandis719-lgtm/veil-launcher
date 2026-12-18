package com.example.ads

/**
 * Adsterra ad inventory — the five operator-supplied zones, each bound to one placement.
 *
 * Every zone key below is the real key from the Adsterra dashboard. The tag is rebuilt at
 * runtime from [AdPlacement.zoneKey] + [AdPlacement.width]/[AdPlacement.height], so a bare
 * key pasted in Settings is enough; a full pasted snippet is kept verbatim.
 */
object AdConfig {
    const val PROVIDER_NAME = "Adsterra"

    /** Adsterra invoke host used by the operator's zones (bancadeltempoidea.org / zone 22). */
    const val INVOKE_HOST = "https://bancadeltempoidea.org/22"

    /**
     * The five zones and where each one renders.
     *
     * [slotId] is the stable SharedPreferences key for a per-zone override.
     */
    enum class AdPlacement(
        val slotId: String,
        val label: String,
        val zoneKey: String,
        val width: Int,
        val height: Int
    ) {
        HOME_HEADER(
            slotId = "home_header",
            label = "Home header · 468×60",
            zoneKey = "8b6303db3a6e6d7eaea7ee3d1daddf9a",
            width = 468,
            height = 60
        ),
        HOME_DOCK(
            slotId = "home_dock",
            label = "Home above dock · 320×50",
            zoneKey = "c48cac3d5c97c3626726018498e6bf08",
            width = 320,
            height = 50
        ),
        HOME_INLINE(
            slotId = "home_inline",
            label = "Home inline · 300×250",
            zoneKey = "a5630ffe8d9998f227756a109dd8c7fc",
            width = 300,
            height = 250
        ),
        DRAWER_TOP(
            slotId = "drawer_top",
            label = "App drawer · 160×300",
            zoneKey = "2107ba182e91d0c3d90945e37f50193e",
            width = 160,
            height = 300
        ),
        SETTINGS_TOWER(
            slotId = "settings_tower",
            label = "Settings · 160×600",
            zoneKey = "5e0f41635e63845ac1889a8bece09ef7",
            width = 160,
            height = 600
        );

        /** Input used when the operator has not overridden this zone in Settings. */
        val defaultInput: String get() = zoneKey
    }
}
